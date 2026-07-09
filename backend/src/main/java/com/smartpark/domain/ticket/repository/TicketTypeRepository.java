package com.smartpark.domain.ticket.repository;

import com.smartpark.domain.ticket.entity.TicketType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketTypeRepository extends JpaRepository<TicketType, Long> {
    List<TicketType> findByParkId(Long parkId);
    List<TicketType> findByParkIdAndStatus(Long parkId, TicketType.TicketTypeStatus status);
}
