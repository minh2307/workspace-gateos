package com.smartpark.domain.chat.entity;

import com.smartpark.domain.chat.model.ChatEnums.MessageRole;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "chat_messages")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChatMessageEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "session_id") private ChatSessionEntity session;
    @Enumerated(EnumType.STRING) @Column(name = "sender_role", nullable = false, length = 20) private MessageRole senderRole;
    @Column(nullable = false, columnDefinition = "TEXT") private String content;
    @Column(name = "model_name", length = 120) private String modelName;
    @Column(name = "prompt_tokens") private Integer promptTokens;
    @Column(name = "response_tokens") private Integer responseTokens;
    @Column(nullable = false) private boolean grounded;
    @Column(name = "fallback_used", nullable = false) private boolean fallbackUsed;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
}
