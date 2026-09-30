package com.smartpark.domain.inventory.entity;

import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.ticket.entity.TicketType;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_inventory_reservations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_inventory_reservation_code", columnNames = "reservation_code"),
        @UniqueConstraint(name = "uk_inventory_order_ticket_type", columnNames = {"order_id", "ticket_type_id"})
})
@EntityListeners(AuditingEntityListener.class)
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TicketInventoryReservation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "reservation_code", nullable = false, length = 50)
    private String reservationCode;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "order_id", nullable = false)
    private Order order;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "ticket_type_id", nullable = false)
    private TicketType ticketType;
    @Column(nullable = false)
    private Integer quantity;
    @Column(name = "visit_date", nullable = false)
    private LocalDate visitDate;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private ReservationStatus status;
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;
    @Column(name = "released_at")
    private LocalDateTime releasedAt;
    @Column(name = "release_reason")
    private String releaseReason;
    @CreatedDate @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @LastModifiedDate @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
    @Version
    private Long version;

    @PrePersist
    void initializeTimestamps() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void touchUpdatedAt() { updatedAt = LocalDateTime.now(); }

    public enum ReservationStatus { RESERVED, CONFIRMED, RELEASED, EXPIRED, CANCELLED }
}
