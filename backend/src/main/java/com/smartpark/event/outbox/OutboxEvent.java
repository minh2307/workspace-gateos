package com.smartpark.event.outbox;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity @Table(name="transaction_outbox")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OutboxEvent {
    @Id @Column(name="event_id", length=36) private String eventId;
    @Column(name="aggregate_type", nullable=false, length=80) private String aggregateType;
    @Column(name="aggregate_id", nullable=false, length=100) private String aggregateId;
    @Column(name="event_type", nullable=false, length=100) private String eventType;
    @Column(nullable=false, length=120) private String topic;
    @Column(name="payload_json", nullable=false, columnDefinition="json") private String payloadJson;
    @Column(name="headers_json", columnDefinition="json") private String headersJson;
    @Enumerated(EnumType.STRING) @Column(nullable=false) @Builder.Default private Status status=Status.NEW;
    @Column(name="retry_count", nullable=false) @Builder.Default private int retryCount=0;
    @Column(name="next_attempt_at") private LocalDateTime nextAttemptAt;
    @Column(name="published_at") private LocalDateTime publishedAt;
    @Column(name="last_error", length=1000) private String lastError;
    @Column(name="created_at", nullable=false, updatable=false) private LocalDateTime createdAt;
    @Column(name="updated_at", nullable=false) private LocalDateTime updatedAt;
    @Version private long version;
    public enum Status { NEW, PUBLISHED, FAILED, DEAD }
    @PrePersist void create(){ var now=LocalDateTime.now(); if(eventId==null) eventId=UUID.randomUUID().toString(); createdAt=now; updatedAt=now; }
    @PreUpdate void update(){ updatedAt=LocalDateTime.now(); }
}
