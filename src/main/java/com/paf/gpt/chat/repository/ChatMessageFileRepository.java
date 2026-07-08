package com.paf.gpt.chat.repository;

import com.paf.gpt.chat.entity.ChatMessageFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageFileRepository extends JpaRepository<ChatMessageFile, Long> {
}
