package com.smartpark.event.consumer;
import jakarta.persistence.*; import lombok.*; import java.io.Serializable; import java.time.LocalDateTime;
@Entity @Table(name="processed_event") @IdClass(ProcessedEvent.Key.class)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ProcessedEvent {
 @Id @Column(name="event_id",length=36) private String eventId; @Id @Column(name="consumer_name",length=100) private String consumerName;
 @Column(name="event_type",nullable=false,length=100) private String eventType; @Column(name="processed_at",nullable=false) private LocalDateTime processedAt;
 @Data @NoArgsConstructor @AllArgsConstructor public static class Key implements Serializable { private String eventId; private String consumerName; }
}
