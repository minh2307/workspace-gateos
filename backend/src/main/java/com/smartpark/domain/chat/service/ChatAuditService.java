package com.smartpark.domain.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.audit.entity.AuditLog;
import com.smartpark.domain.audit.repository.AuditLogRepository;
import com.smartpark.domain.chat.model.ChatEnums.ChatMode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.Map;

@Service @RequiredArgsConstructor @Slf4j
public class ChatAuditService {
    private final AuditLogRepository repository;
    private final ObjectMapper mapper;

    public void record(String action, Long userId, Long sessionId, ChatMode mode, String outcome) {
        try {
            repository.save(AuditLog.builder().userId(userId).action(action).targetTable("chat_sessions")
                    .recordId(sessionId).newValues(mapper.writeValueAsString(Map.of(
                            "mode", mode == null ? "UNKNOWN" : mode.name(),
                            "outcome", outcome == null ? "NONE" : outcome)))
                    .createdAt(LocalDateTime.now()).build());
        } catch (Exception ex) {
            log.error("Chat audit insert failed for action={}", action, ex);
        }
    }
}
