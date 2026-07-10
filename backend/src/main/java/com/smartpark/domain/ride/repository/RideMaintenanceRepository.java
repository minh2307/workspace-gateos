package com.smartpark.domain.ride.repository;

import com.smartpark.domain.ride.entity.RideMaintenance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RideMaintenanceRepository extends JpaRepository<RideMaintenance, Long> {
    List<RideMaintenance> findByRideId(Long rideId);
    List<RideMaintenance> findByStatusAndStartTimeBefore(RideMaintenance.MaintenanceStatus status, LocalDateTime now);
    List<RideMaintenance> findByStatusAndEndTimeBefore(RideMaintenance.MaintenanceStatus status, LocalDateTime now);
}
