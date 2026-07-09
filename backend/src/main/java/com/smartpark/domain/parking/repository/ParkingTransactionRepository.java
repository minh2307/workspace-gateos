package com.smartpark.domain.parking.repository;

import com.smartpark.domain.parking.entity.ParkingTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParkingTransactionRepository extends JpaRepository<ParkingTransaction, Long> {
    Optional<ParkingTransaction> findByVehiclePlateAndStatus(String plate, ParkingTransaction.ParkingStatus status);
    List<ParkingTransaction> findByParkingLotId(Long lotId);
}
