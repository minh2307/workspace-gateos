package com.smartpark.domain.incident.repository;

import com.smartpark.domain.incident.entity.Incident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;

@Repository
public interface IncidentRepository extends JpaRepository<Incident, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"zone", "zone.park"})
    Page<Incident> findAll(Pageable pageable);
    List<Incident> findByZoneId(Long zoneId);
    List<Incident> findByStatus(Incident.IncidentStatus status);
    List<Incident> findBySeverity(Incident.IncidentSeverity severity);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"zone", "zone.park"})
    Page<Incident> findByZoneParkIdIn(List<Long> parkIds, Pageable pageable);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"zone", "zone.park"})
    Optional<Incident> findByIdAndZoneParkIdIn(Long id, List<Long> parkIds);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"zone", "zone.park"})
    Optional<Incident> findById(Long id);
}
