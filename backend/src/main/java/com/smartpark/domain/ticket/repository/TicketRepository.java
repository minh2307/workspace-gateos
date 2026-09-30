package com.smartpark.domain.ticket.repository;

import com.smartpark.domain.ticket.entity.Ticket;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {
    @Override
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Page<Ticket> findAll(Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Optional<Ticket> findByTicketCode(String ticketCode);

    @Query("SELECT t FROM Ticket t WHERE t.id = :id AND t.ticketType.park.id IN :parkIds")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Optional<Ticket> findByIdAndParkIds(Long id, List<Long> parkIds);

    @Query("SELECT t FROM Ticket t WHERE t.ticketCode = :ticketCode AND t.ticketType.park.id IN :parkIds")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Optional<Ticket> findByTicketCodeAndParkIds(String ticketCode, List<Long> parkIds);

    @Query("SELECT t FROM Ticket t WHERE t.ticketType.park.id IN :parkIds")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Page<Ticket> findByParkIds(List<Long> parkIds, Pageable pageable);

    @Query("SELECT t FROM Ticket t WHERE t.id = :id AND t.customer.userId = :userId")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Optional<Ticket> findByIdAndCustomerUserId(Long id, Long userId);

    @Query("SELECT t FROM Ticket t WHERE t.ticketCode = :ticketCode AND t.customer.userId = :userId")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Optional<Ticket> findByTicketCodeAndCustomerUserId(String ticketCode, Long userId);

    /** Pessimistic lock để tránh double check-in (BR-TKT-02) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Ticket t WHERE t.ticketCode = :code")
    Optional<Ticket> findByTicketCodeForUpdate(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Ticket t WHERE t.ticketCode = :code AND t.ticketType.park.id IN :parkIds")
    Optional<Ticket> findByTicketCodeAndParkIdsForUpdate(String code, List<Long> parkIds);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    Page<Ticket> findByCustomerId(Long customerId, Pageable pageable);
    List<Ticket> findByCustomerIdAndStatus(Long customerId, Ticket.TicketStatus status);
    List<Ticket> findByStatusAndValidDateBefore(Ticket.TicketStatus status, LocalDate date);
    List<Ticket> findByBookingId(Long bookingId);
    long countByOrderItemId(Long orderItemId);

    @Query("SELECT t FROM Ticket t JOIN FETCH t.ticketType WHERE t.orderItemId IN (SELECT oi.id FROM OrderItem oi WHERE oi.order.orderCode = :orderCode)")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    List<Ticket> findByOrderCode(String orderCode);

    @Query("SELECT t FROM Ticket t JOIN FETCH t.ticketType WHERE t.customer.userId = :userId AND t.orderItemId IN (SELECT oi.id FROM OrderItem oi WHERE oi.order.orderCode = :orderCode)")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    List<Ticket> findByOrderCodeAndCustomerUserId(String orderCode, Long userId);

    @Query("SELECT t FROM Ticket t JOIN FETCH t.ticketType WHERE t.ticketType.park.id IN :parkIds AND t.orderItemId IN (SELECT oi.id FROM OrderItem oi WHERE oi.order.orderCode = :orderCode)")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticketType", "ticketType.park"})
    List<Ticket> findByOrderCodeAndParkIds(String orderCode, List<Long> parkIds);
}
