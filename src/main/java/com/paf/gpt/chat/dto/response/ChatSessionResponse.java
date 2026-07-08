package com.paf.gpt.chat.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatSessionResponse {

    private UUID id;
    private String modelName;
    private String title;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
