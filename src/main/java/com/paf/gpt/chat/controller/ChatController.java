package com.paf.gpt.chat.controller;

import com.paf.gpt.chat.dto.request.CreateSessionRequest;
import com.paf.gpt.chat.dto.request.UpdateSessionRequest;
import com.paf.gpt.chat.dto.response.ChatMessageResponse;
import com.paf.gpt.chat.dto.response.ChatSessionResponse;
import com.paf.gpt.chat.service.ChatService;
import com.paf.gpt.dto.response.ApiResponse;
import com.paf.gpt.user.entity.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Slf4j
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/sessions")
    public ResponseEntity<ApiResponse<ChatSessionResponse>> createSession(
            @Valid @RequestBody CreateSessionRequest request,
            @AuthenticationPrincipal User user) {
        log.info("POST /api/chat/sessions | user={} | modelName={} | title={}",
                user.getUsername(), request.getModelName(), request.getTitle());
        ChatSessionResponse session = chatService.createSession(request, user);
        return ResponseEntity.ok(ApiResponse.<ChatSessionResponse>builder()
                .success(true)
                .message("Session created")
                .data(session)
                .build());
    }

    @GetMapping("/sessions")
    public ResponseEntity<ApiResponse<List<ChatSessionResponse>>> getSessions(
            @AuthenticationPrincipal User user) {
        log.info("GET /api/chat/sessions | user={}", user.getUsername());
        List<ChatSessionResponse> sessions = chatService.getUserSessions(user);
        return ResponseEntity.ok(ApiResponse.<List<ChatSessionResponse>>builder()
                .success(true)
                .message("Sessions retrieved")
                .data(sessions)
                .build());
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<Void>> deleteSession(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal User user) {
        log.info("DELETE /api/chat/sessions/{} | user={}", sessionId, user.getUsername());
        chatService.deleteSession(sessionId, user);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .success(true)
                .message("Session deleted")
                .build());
    }

    @PutMapping("/sessions/{sessionId}")
    public ResponseEntity<ApiResponse<ChatSessionResponse>> updateSession(
            @PathVariable UUID sessionId,
            @Valid @RequestBody UpdateSessionRequest request,
            @AuthenticationPrincipal User user) {
        log.info("PUT /api/chat/sessions/{} | user={} | title={} | model={}",
                sessionId, user.getUsername(), request.getTitle(), request.getModelName());
        ChatSessionResponse session = chatService.updateSession(sessionId, request, user);
        return ResponseEntity.ok(ApiResponse.<ChatSessionResponse>builder()
                .success(true)
                .message("Session updated")
                .data(session)
                .build());
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public ResponseEntity<ApiResponse<List<ChatMessageResponse>>> getSessionMessages(
            @PathVariable UUID sessionId,
            @AuthenticationPrincipal User user) {
        log.info("GET /api/chat/sessions/{}/messages | user={}", sessionId, user.getUsername());
        List<ChatMessageResponse> messages = chatService.getSessionMessages(sessionId, user);
        return ResponseEntity.ok(ApiResponse.<List<ChatMessageResponse>>builder()
                .success(true)
                .data(messages)
                .build());
    }

    @PostMapping(value = "/sessions/{sessionId}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sendMessage(
            @PathVariable UUID sessionId,
            @RequestPart("content") String content,
            @RequestPart("model") String model,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @AuthenticationPrincipal User user) {
        log.info("POST /api/chat/sessions/{}/messages | user={} | content={} | files={}",
                sessionId, user.getUsername(),
                content.length() > 100 ? content.substring(0, 100) + "..." : content,
                files != null ? files.size() : 0);
        SseEmitter emitter = new SseEmitter(1_800_000L);
        chatService.sendMessageStream(sessionId, content, files, user, model,  emitter);
        return emitter;
    }
}
