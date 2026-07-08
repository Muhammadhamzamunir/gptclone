package com.paf.gpt.chat.memory;

import com.paf.gpt.chat.entity.ChatMessage;
import com.paf.gpt.chat.entity.ChatSession;
import com.paf.gpt.chat.repository.ChatMessageRepository;
import com.paf.gpt.chat.repository.ChatSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class OracleChatMemory implements ChatMemory {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;

    private static final int DEFAULT_WINDOW_SIZE = 20;

    @Override
    public void add(String conversationId, Message message) {
        add(conversationId, List.of(message));
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        UUID sessionId = UUID.fromString(conversationId);
        ChatSession session = chatSessionRepository.findById(sessionId)
                .orElseThrow(() -> new RuntimeException("Session not found"));

        for (Message message : messages) {
            ChatMessage entity = ChatMessage.builder()
                    .session(session)
                    .role(extractRole(message))
                    .content(message.getText())
                    .build();
            chatMessageRepository.save(entity);
        }
        log.debug("Added {} messages to memory for session={}", messages.size(), conversationId);
    }

    @Override
    public List<Message> get(String conversationId) {
        UUID sessionId = UUID.fromString(conversationId);
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);

        int start = Math.max(0, messages.size() - DEFAULT_WINDOW_SIZE);
        List<ChatMessage> recent = messages.subList(start, messages.size());

        log.debug("Retrieved {} messages from memory for session={}", recent.size(), conversationId);
        return recent.stream()
                .map(this::toSpringMessage)
                .toList();
    }

    @Override
    public void clear(String conversationId) {
        UUID sessionId = UUID.fromString(conversationId);
        chatMessageRepository.deleteBySessionId(sessionId);
        log.info("Cleared memory for session={}", conversationId);
    }

    private String extractRole(Message message) {
        if (message instanceof UserMessage) return "user";
        if (message instanceof AssistantMessage) return "assistant";
        if (message instanceof SystemMessage) return "system";
        return "user";
    }

    private Message toSpringMessage(ChatMessage entity) {
        return switch (entity.getRole()) {
            case "user" -> new UserMessage(entity.getContent());
            case "assistant" -> new AssistantMessage(entity.getContent());
            case "system" -> new SystemMessage(entity.getContent());
            default -> new UserMessage(entity.getContent());
        };
    }
}
