package com.smartpark.domain.ride.repository;

import com.smartpark.domain.ride.entity.Ride;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RideRepository extends JpaRepository<Ride, Long> {

    @EntityGraph(attributePaths = {"zone", "zone.park", "rideCategory"})
    Page<Ride> findAll(Pageable pageable);
    @EntityGraph(attributePaths = {"zone", "zone.park"})
    Page<Ride> findByZoneParkIdIn(List<Long> parkIds, Pageable pageable);
    @EntityGraph(attributePaths = {"zone", "zone.park"})
    Optional<Ride> findByIdAndZoneParkIdIn(Long id, List<Long> parkIds);
    @EntityGraph(attributePaths = {"zone", "zone.park"})
    Optional<Ride> findById(Long id);
    Optional<Ride> findByCode(String code);
    List<Ride> findByZoneId(Long zoneId);
    List<Ride> findByStatus(Ride.RideStatus status);
    boolean existsByCode(String code);
}
