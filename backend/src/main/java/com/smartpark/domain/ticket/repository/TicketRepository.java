package com.smartpark.domain.ticket.repository;

import com.smartpark.domain.ticket.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {
    Optional<Ticket> findByTicketCode(String ticketCode);
    List<Ticket> findByCustomerId(Long customerId);
    List<Ticket> findByCustomerIdAndStatus(Long customerId, Ticket.TicketStatus status);
    List<Ticket> findByStatusAndValidDateBefore(Ticket.TicketStatus status, LocalDate date);
}
