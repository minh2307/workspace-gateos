package com.smartpark.domain.chat.repository;

import com.smartpark.domain.chat.entity.ChatSessionEntity;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSessionEntity, Long> {
    Optional<ChatSessionEntity> findBySessionCodeAndUserId(String sessionCode, Long userId);
    Page<ChatSessionEntity> findByUserIdOrderByUpdatedAtDesc(Long userId, Pageable pageable);
    long deleteByUserId(Long userId);
}
