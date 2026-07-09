package com.smartpark.domain.ticket.repository;

import com.smartpark.domain.ticket.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CheckInRepository extends JpaRepository<CheckIn, Long> {
    List<CheckIn> findByTicketId(Long ticketId);
    boolean existsByTicketId(Long ticketId);
}
