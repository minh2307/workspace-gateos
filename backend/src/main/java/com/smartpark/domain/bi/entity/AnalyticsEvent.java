package com.smartpark.domain.bi.entity;

/**
 * Compatibility event vocabulary used by existing domain services.
 * Persistence and transport are handled exclusively by the transactional outbox.
 */
public final class AnalyticsEvent {
    private AnalyticsEvent() {}

    public enum EventType {
        TICKET_PURCHASED,
        BOOKING_CREATED,
        BOOKING_CANCELLED,
        BOOKING_EXPIRED,
        PAYMENT_COMPLETED,
        PAYMENT_FAILED,
        CHECK_IN,
        RIDE_USED,
        REFUND_ISSUED,
        MEMBERSHIP_UPGRADED,
        COUPON_USED
    }
}
