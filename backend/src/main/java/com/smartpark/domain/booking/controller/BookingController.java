package com.smartpark.domain.booking.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.domain.booking.dto.BookingRequest;
import com.smartpark.domain.booking.entity.Booking;
import com.smartpark.domain.booking.service.BookingService;
import com.smartpark.domain.booking.dto.BookingResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
@org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<BookingResponse>> createBooking(
            @RequestBody BookingRequest request,
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        throw new ConflictException("CHECKOUT_REQUIRED",
                "Direct booking creation is disabled; use /api/v1/orders/checkout so inventory is reserved safely");
    }

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<BookingResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.findAll(pageable).map(BookingResponse::from)));
    }

    @GetMapping("/history/{customerId}")
    public ResponseEntity<ApiResponse<Page<BookingResponse>>> findByCustomer(
            @PathVariable Long customerId, Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(bookingService.findByCustomer(customerId, pageable).map(BookingResponse::from)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BookingResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(BookingResponse.from(bookingService.findById(id))));
    }

    @GetMapping("/code/{code}")
    public ResponseEntity<ApiResponse<BookingResponse>> findByCode(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(BookingResponse.from(bookingService.findByCode(code))));
    }

    @PostMapping("/{code}/confirm")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<BookingResponse>> confirmPayment(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(BookingResponse.from(bookingService.confirmPayment(code))));
    }

    @PutMapping("/{code}/cancel")
    public ResponseEntity<ApiResponse<BookingResponse>> cancelBooking(
            @PathVariable String code,
            @RequestParam(defaultValue = "User requested cancellation") String reason) {
        return ResponseEntity.ok(ApiResponse.success(BookingResponse.from(bookingService.cancel(code, reason))));
    }

    @PatchMapping("/{id}/status")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<BookingResponse>> updateStatus(@PathVariable Long id, @RequestParam Booking.BookingStatus status) {
        return ResponseEntity.ok(ApiResponse.success(BookingResponse.from(bookingService.updateStatus(id, status))));
    }
}
