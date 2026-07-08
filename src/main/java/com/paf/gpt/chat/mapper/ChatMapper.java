package com.paf.gpt.chat.mapper;

import com.paf.gpt.chat.dto.response.ChatMessageResponse;
import com.paf.gpt.chat.dto.response.ChatSessionResponse;
import com.paf.gpt.chat.entity.ChatMessage;
import com.paf.gpt.chat.entity.ChatSession;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ChatMapper {

    ChatSessionResponse toSessionResponse(ChatSession session);

    @Mapping(target = "files", expression = "java(mapFiles(message.getFiles()))")
    ChatMessageResponse toMessageResponse(ChatMessage message);

    default java.util.List<ChatMessageResponse.FileResponse> mapFiles(java.util.List<com.paf.gpt.chat.entity.ChatMessageFile> files) {
        if (files == null) return java.util.List.of();
        return files.stream().map(f -> ChatMessageResponse.FileResponse.builder()
                .id(f.getId())
                .originalFileName(f.getOriginalFileName())
                .fileType(f.getFileType())
                .fileSize(f.getFileSize())
                .build()).toList();
    }
}
