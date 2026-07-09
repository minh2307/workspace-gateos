package com.smartpark.domain.booking.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.booking.entity.Booking;
import com.smartpark.domain.booking.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<Booking>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.findAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Booking>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.findById(id)));
    }

    @GetMapping("/code/{code}")
    public ResponseEntity<ApiResponse<Booking>> findByCode(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.findByCode(code)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<Booking>> updateStatus(@PathVariable Long id, @RequestParam Booking.BookingStatus status) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.updateStatus(id, status)));
    }
}
