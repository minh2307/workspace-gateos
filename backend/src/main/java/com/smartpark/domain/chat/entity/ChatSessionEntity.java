package com.smartpark.domain.chat.entity;

import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.chat.model.ChatEnums.*;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "chat_sessions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ChatSessionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "session_code", nullable = false, unique = true, length = 48) private String sessionCode;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") private User user;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private ChatMode mode;
    @Column(length = 160) private String title;
    @Column(columnDefinition = "TEXT") private String summary;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private SessionStatus status;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
