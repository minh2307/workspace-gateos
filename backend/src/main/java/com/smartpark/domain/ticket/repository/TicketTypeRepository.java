package com.smartpark.domain.ticket.repository;

import com.smartpark.domain.ticket.entity.TicketType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import java.util.List;

@Repository
public interface TicketTypeRepository extends JpaRepository<TicketType, Long> {
    @Override
    @EntityGraph(attributePaths = "park")
    List<TicketType> findAll();

    @EntityGraph(attributePaths = "park")
    List<TicketType> findByParkId(Long parkId);

    @EntityGraph(attributePaths = "park")
    List<TicketType> findByParkIdAndStatus(Long parkId, TicketType.TicketTypeStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TicketType t WHERE t.id = :id")
    Optional<TicketType> findByIdForUpdate(Long id);
}
