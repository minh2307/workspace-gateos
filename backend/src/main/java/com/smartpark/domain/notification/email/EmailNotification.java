package com.smartpark.domain.notification.email;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_notifications")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmailNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name="notification_code", nullable=false, unique=true, length=50) private String notificationCode;
    @Column(name="business_key", nullable=false, unique=true, length=180) private String businessKey;
    @Column(nullable=false, length=254) private String recipient;
    @Column(nullable=false, length=200) private String subject;
    @Column(name="template_code", nullable=false, length=80) private String templateCode;
    @Column(name="reference_type", nullable=false, length=40) private String referenceType;
    @Column(name="reference_id", nullable=false, length=100) private String referenceId;
    @Column(name="payload_json", nullable=false, columnDefinition="json") private String payloadJson;
    @Enumerated(EnumType.STRING) @Column(nullable=false) @Builder.Default private Status status=Status.QUEUED;
    @Column(name="attempts", nullable=false) @Builder.Default private int attempts=0;
    @Column(name="max_retry", nullable=false) private int maxRetry;
    @Column(name="manual_retry_count", nullable=false) @Builder.Default private int manualRetryCount=0;
    @Column(name="next_attempt_at") private LocalDateTime nextAttemptAt;
    @Column(name="last_error", length=500) private String lastError;
    @Column(name="last_error_code", length=80) private String lastErrorCode;
    @Column(name="provider_message_id", length=255) private String providerMessageId;
    @Column(name="processing_started_at") private LocalDateTime processingStartedAt;
    @Column(name="sent_at") private LocalDateTime sentAt;
    @Column(name="created_at", nullable=false, updatable=false) private LocalDateTime createdAt;
    @Column(name="updated_at", nullable=false) private LocalDateTime updatedAt;
    @Version private Long version;
    public enum Status { QUEUED, PROCESSING, SENT, RETRY, FAILED }
    @PrePersist void create(){ LocalDateTime n=LocalDateTime.now(); createdAt=n; updatedAt=n; }
    @PreUpdate void update(){ updatedAt=LocalDateTime.now(); }
}
