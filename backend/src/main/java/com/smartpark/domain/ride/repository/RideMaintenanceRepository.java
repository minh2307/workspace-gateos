package com.smartpark.domain.ride.repository;

import com.smartpark.domain.ride.entity.RideMaintenance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface RideMaintenanceRepository extends JpaRepository<RideMaintenance, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ride", "ride.zone", "ride.zone.park"})
    Page<RideMaintenance> findAll(Pageable pageable);
    List<RideMaintenance> findByRideId(Long rideId);
    List<RideMaintenance> findByStatusAndStartTimeBefore(RideMaintenance.MaintenanceStatus status, LocalDateTime now);
    List<RideMaintenance> findByStatusAndEndTimeBefore(RideMaintenance.MaintenanceStatus status, LocalDateTime now);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ride", "ride.zone", "ride.zone.park"})
    Page<RideMaintenance> findByRideZoneParkIdIn(List<Long> parkIds, Pageable pageable);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ride", "ride.zone", "ride.zone.park"})
    Optional<RideMaintenance> findByIdAndRideZoneParkIdIn(Long id, List<Long> parkIds);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"ride", "ride.zone", "ride.zone.park"})
    Optional<RideMaintenance> findById(Long id);
}
