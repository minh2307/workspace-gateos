package com.smartpark.domain.chat.repository;

import com.smartpark.domain.chat.entity.ChatMessageEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {
    List<ChatMessageEntity> findBySessionIdOrderByCreatedAtDescIdDesc(Long sessionId, Pageable pageable);
    long countBySessionId(Long sessionId);
}
