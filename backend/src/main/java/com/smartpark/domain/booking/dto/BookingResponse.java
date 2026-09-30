package com.smartpark.domain.booking.dto;

import com.smartpark.domain.booking.entity.Booking;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BookingResponse(String bookingCode, BigDecimal total, BigDecimal discount, String couponCode,
                              LocalDateTime expiresAt, Booking.PaymentStatus paymentStatus,
                              Booking.BookingStatus status, LocalDateTime createdAt) {
    public static BookingResponse from(Booking b) { return new BookingResponse(b.getBookingCode(), b.getTotalAmount(),
            b.getDiscountAmount(), b.getCouponCode(), b.getExpiresAt(), b.getPaymentStatus(), b.getStatus(), b.getCreatedAt()); }
}
