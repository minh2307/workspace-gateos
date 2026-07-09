package com.smartpark.domain.booking.repository;

import com.smartpark.domain.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    Optional<Booking> findByBookingCode(String bookingCode);
    List<Booking> findByCustomerId(Long customerId);
    List<Booking> findByCustomerIdAndStatus(Long customerId, Booking.BookingStatus status);
}
