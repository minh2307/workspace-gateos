package com.smartpark.domain.booking.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.booking.entity.Booking;
import com.smartpark.domain.booking.repository.BookingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;

    @Transactional(readOnly = true)
    public Page<Booking> findAll(Pageable pageable) {
        return bookingRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Booking findById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Booking không tồn tại: " + id));
    }

    @Transactional(readOnly = true)
    public Booking findByCode(String code) {
        return bookingRepository.findByBookingCode(code)
                .orElseThrow(() -> new BusinessException("Mã Booking không tồn tại: " + code));
    }

    @Transactional
    public Booking updateStatus(Long id, Booking.BookingStatus status) {
        Booking booking = findById(id);
        booking.setStatus(status);
        return bookingRepository.save(booking);
    }
}
