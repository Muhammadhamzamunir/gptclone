package com.paf.gpt.chat.service;

import com.paf.gpt.chat.dto.request.CreateSessionRequest;
import com.paf.gpt.chat.dto.request.UpdateSessionRequest;
import com.paf.gpt.chat.dto.response.ChatMessageResponse;
import com.paf.gpt.chat.dto.response.ChatSessionResponse;
import com.paf.gpt.chat.entity.ChatMessage;
import com.paf.gpt.chat.entity.ChatMessageFile;
import com.paf.gpt.chat.entity.ChatSession;
import com.paf.gpt.chat.mapper.ChatMapper;
import com.paf.gpt.chat.memory.OracleChatMemory;
import com.paf.gpt.chat.repository.ChatMessageRepository;
import com.paf.gpt.chat.repository.ChatSessionRepository;
import com.paf.gpt.user.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@Slf4j
public class ChatService {

    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final ChatClient chatClient;
    private final OracleChatMemory chatMemory;
    private final ChatMapper chatMapper;
    private final FileStorageService fileStorageService;
    private final VllmModelService modelService;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    public ChatService(ChatClient.Builder chatClientBuilder, ChatSessionRepository sessionRepository,
                       ChatMessageRepository messageRepository, OracleChatMemory chatMemory,
                       ChatMapper chatMapper, FileStorageService fileStorageService,
                       VllmModelService modelService) {
        this.chatClient = chatClientBuilder.build();
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.chatMemory = chatMemory;
        this.chatMapper = chatMapper;
        this.fileStorageService = fileStorageService;
        this.modelService = modelService;
    }

    @Transactional
    public ChatSessionResponse createSession(CreateSessionRequest request, User user) {
        log.info("Creating session for user={} model={}", user.getUsername(), request.getModelName());
        ChatSession session = ChatSession.builder()
                .user(user)
                .modelName(request.getModelName())
                .title(request.getTitle() != null ? request.getTitle() : "New Chat")
                .build();
        return chatMapper.toSessionResponse(sessionRepository.save(session));
    }

    @Transactional(readOnly = true)
    public List<ChatSessionResponse> getUserSessions(User user) {
        log.info("Fetching sessions for user={}", user.getUsername());
        return sessionRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(chatMapper::toSessionResponse)
                .toList();
    }

    @Transactional
    public void deleteSession(UUID sessionId, User user) {
        log.info("Deleting session={} for user={}", sessionId, user.getUsername());
        ChatSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("Session not found"));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized");
        }
        messageRepository.deleteBySessionId(sessionId);
        sessionRepository.deleteById(sessionId);
    }

    @Transactional
    public ChatSessionResponse updateSession(UUID sessionId, UpdateSessionRequest request, User user) {
        log.info("Updating session={} for user={} title={} model={}", sessionId, user.getUsername(),
                request.getTitle(), request.getModelName());
        ChatSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("Session not found"));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized");
        }
        if (request.getTitle() != null) session.setTitle(request.getTitle());
        if (request.getModelName() != null) session.setModelName(request.getModelName());
        return chatMapper.toSessionResponse(sessionRepository.save(session));
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getSessionMessages(UUID sessionId, User user) {
        log.info("Fetching messages for session={} user={}", sessionId, user.getUsername());
        ChatSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("Session not found"));
        if (!session.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized");
        }
        return messageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId).stream()
                .map(chatMapper::toMessageResponse)
                .toList();
    }

    public void sendMessageStream(UUID sessionId, String content,
                                  List<MultipartFile> files, User user, String model, SseEmitter emitter) {
        log.info("Sending message to session={} user={} model{} files={}", sessionId, model, user.getUsername(),
                files != null ? files.size() : 0);

        ChatSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("Session not found"));
        if (!session.getUser().getId().equals(user.getId())) {
            try {
                emitter.send(SseEmitter.event().name("error").data("Unauthorized"));
            } catch (IOException ignored) {}
            emitter.complete();
            return;
        }

        executor.submit(() -> {
            try {
                // 1. Build user message (saved at end with assistant message)
                final ChatMessage[] userMessageHolder = {ChatMessage.builder()
                        .session(session)
                        .role("user")
                        .content(content)
                        .modelUsed(model)
                        .build()};
                final boolean[] userMessageSaved = {false};
                session.setModelName(model);

                // 2. Process files
                String fullPrompt = content;
                List<Media> mediaList = new ArrayList<>();
                boolean modelSupportsVision = modelService.supportsVision(session.getModelName());

                if (files != null && !files.isEmpty()) {
                    userMessageHolder[0] = messageRepository.save(userMessageHolder[0]);
                    userMessageSaved[0] = true;
                    List<ChatMessageFile> storedFiles = fileStorageService.storeFiles(files, userMessageHolder[0]);
                    userMessageHolder[0].setFiles(storedFiles);
                    messageRepository.save(userMessageHolder[0]);

                    StringBuilder fileContext = new StringBuilder();
                    for (ChatMessageFile file : storedFiles) {
                        String ext = file.getFileType().toLowerCase();

                        if (modelSupportsVision && isImage(ext)) {
                            Media media = Media.builder()
                                    .mimeType(MimeTypeUtils.parseMimeType(getMimeType(ext)))
                                    .data(new FileSystemResource(new File(file.getStoredPath())))
                                    .build();
                            mediaList.add(media);
                            log.info("Attached image: {} mimeType={} path={}",
                                    file.getOriginalFileName(), getMimeType(ext), file.getStoredPath());
                        } else if (isTextReadable(ext)) {
                            String text = fileStorageService.extractTextFromFile(file.getStoredPath());
                            fileContext.append("\n--- File: ").append(file.getOriginalFileName()).append(" ---\n");
                            fileContext.append(text).append("\n");
                        }
                    }

                    if (!fileContext.isEmpty()) {
                        fullPrompt = "Context from uploaded files:\n" + fileContext + "\n\nUser message: " + content;
                    }
                }

                log.info("Model={} supportsVision={} mediaCount={}", session.getModelName(),
                        modelSupportsVision, mediaList.size());

                // 3. Auto-title from first message
                if ("New Chat".equals(session.getTitle())) {
                    String title = content.length() > 50 ? content.substring(0, 50) + "..." : content;
                    session.setTitle(title);
                    sessionRepository.save(session);
                }

                // 4. Build current user message with media
                UserMessage aiUserMessage;
                if (!mediaList.isEmpty()) {
                    aiUserMessage = UserMessage.builder()
                            .text(fullPrompt)
                            .media(mediaList)
                            .build();
                    log.info("Built UserMessage with {} media items, text={}", mediaList.size(),
                            fullPrompt.length() > 100 ? fullPrompt.substring(0, 100) + "..." : fullPrompt);
                } else {
                    aiUserMessage = new UserMessage(fullPrompt);
                    log.info("Built UserMessage with NO media, text={}",
                            fullPrompt.length() > 100 ? fullPrompt.substring(0, 100) + "..." : fullPrompt);
                }

                // 5. Load history from memory and append current user message
                List<Message> history = chatMemory.get(String.valueOf(sessionId));
                List<Message> allMessages = new ArrayList<>(history);
                boolean alreadyInHistory = !history.isEmpty()
                        && history.get(history.size() - 1) instanceof UserMessage last
                        && last.getText().equals(fullPrompt);
                if (!alreadyInHistory) {
                    allMessages.add(aiUserMessage);
                }
                System.out.println(aiUserMessage.toString());

                log.info("Total messages to LLM: {} (history={} + current=1)", allMessages.size(), history.size());

                // 6. Stream using chatClient with messages + options
                OpenAiChatOptions options = OpenAiChatOptions.builder().model(model).build();

                StringBuilder responseBuilder = new StringBuilder();

                Flux<String> flux = chatClient.prompt()
                        .messages(allMessages)
                        .options(options)
                        .stream()
                        .content();

                flux.subscribe(
                        token -> {
                            try {
                                responseBuilder.append(token);
                                emitter.send(SseEmitter.event()
                                        .name("message")
                                        .data(Map.of("token", token)));
                            } catch (IOException e) {
                                log.error("SSE send error", e);
                            }
                        },
                        error -> {
                            log.error("Stream error for session={}", sessionId, error);
                            try {
                                emitter.send(SseEmitter.event()
                                        .name("error")
                                        .data(Map.of("error", error.getMessage())));
                                emitter.complete();
                            } catch (IOException e) {
                                log.error("SSE error send failed", e);
                            }
                        },
                        () -> {
                            try {
                                String completeResponse = responseBuilder.toString();

                                if (!userMessageSaved[0]) {
                                    messageRepository.save(userMessageHolder[0]);
                                }

                                ChatMessage assistantMessage = ChatMessage.builder()
                                        .session(session)
                                        .role("assistant")
                                        .content(completeResponse)
                                        .modelUsed(session.getModelName())
                                        .build();
                                messageRepository.save(assistantMessage);

                                log.info("Stream complete session={} responseLength={}", sessionId, completeResponse.length());
                                emitter.send(SseEmitter.event()
                                        .name("done")
                                        .data(Map.of("content", completeResponse,
                                                "modelUsed", session.getModelName())));
                                emitter.complete();
                            } catch (Exception e) {
                                log.error("Failed to save response", e);
                                emitter.completeWithError(e);
                            }
                        }
                );

            } catch (Exception e) {
                log.error("Stream processing error session={}", sessionId, e);
                try {
                    emitter.send(SseEmitter.event().name("error").data(Map.of("error", e.getMessage())));
                    emitter.complete();
                } catch (IOException ex) {
                    emitter.completeWithError(ex);
                }
            }
        });
    }

    private boolean isImage(String ext) {
        return List.of("jpg", "jpeg", "png", "gif", "webp").contains(ext);
    }

    private boolean isTextReadable(String ext) {
        return List.of("pdf", "txt", "csv", "json", "xml", "md", "java", "py", "js",
                "ts", "c", "cpp", "h", "cs", "rb", "go", "rs", "sql", "html", "css").contains(ext);
    }

    private String getMimeType(String ext) {
        return switch (ext.toLowerCase()) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            default -> "application/octet-stream";
        };
    }
}
