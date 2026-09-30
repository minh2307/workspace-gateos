package com.smartpark.domain.ticket.repository;

import com.smartpark.domain.ticket.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface CheckInRepository extends JpaRepository<CheckIn, Long> {
    List<CheckIn> findByTicketId(Long ticketId);
    boolean existsByTicketId(Long ticketId);
    @Override
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticket", "ticket.ticketType", "ticket.ticketType.park"})
    Page<CheckIn> findAll(Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ticket", "ticket.ticketType", "ticket.ticketType.park"})
    Page<CheckIn> findByTicketTicketTypeParkIdIn(List<Long> parkIds, Pageable pageable);
}
