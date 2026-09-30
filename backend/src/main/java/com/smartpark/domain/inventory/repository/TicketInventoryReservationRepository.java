package com.smartpark.domain.inventory.repository;

import com.smartpark.domain.inventory.entity.TicketInventoryReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TicketInventoryReservationRepository extends JpaRepository<TicketInventoryReservation, Long> {
    List<TicketInventoryReservation> findByOrderId(Long orderId);
    Optional<TicketInventoryReservation> findByOrderIdAndTicketTypeId(Long orderId, Long ticketTypeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from TicketInventoryReservation r join fetch r.order join fetch r.ticketType where r.id = :id")
    Optional<TicketInventoryReservation> findByIdForUpdate(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from TicketInventoryReservation r join fetch r.order join fetch r.ticketType where r.order.id = :orderId")
    List<TicketInventoryReservation> findByOrderIdForUpdate(Long orderId);

    @Query("select r.id from TicketInventoryReservation r where r.status = 'RESERVED' and r.expiresAt <= :now order by r.expiresAt")
    List<Long> findExpiredIds(LocalDateTime now, Pageable pageable);
}
