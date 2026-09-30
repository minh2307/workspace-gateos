package com.smartpark.domain.bi.service;

import com.smartpark.domain.bi.entity.AnalyticsEvent;
import com.smartpark.event.EventTopics;
import com.smartpark.event.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Adapter that preserves existing callers while routing every event through Kafka's transactional outbox. */
@Component
@RequiredArgsConstructor
public class AnalyticsEventPublisher {
    private final OutboxService outbox;

    public void publish(AnalyticsEvent.EventType eventType,
                        Long userId,
                        String resourceType,
                        Long resourceId,
                        BigDecimal amount,
                        Map<String, Object> metadata) {
        Route route = route(eventType);
        Map<String,Object> payload = new LinkedHashMap<>();
        payload.put("customerId", userId);
        payload.put("resourceType", resourceType);
        payload.put("resourceId", resourceId);
        if (amount != null) payload.put("amount", amount);
        if (metadata != null) payload.putAll(metadata);
        payload.put("occurredAt", LocalDateTime.now().toString());
        outbox.append(route.topic(), route.eventType(), resourceType,
                resourceId == null ? "system" : resourceId, payload);
    }

    public void publish(AnalyticsEvent.EventType eventType, Long userId, String resourceType, Long resourceId) {
        publish(eventType, userId, resourceType, resourceId, null, null);
    }

    private Route route(AnalyticsEvent.EventType type) {
        return switch (type) {
            case PAYMENT_COMPLETED -> new Route(EventTopics.PAYMENT_SUCCESS, "payment.success");
            case TICKET_PURCHASED -> new Route(EventTopics.TICKET_ISSUED, "ticket.issued");
            case CHECK_IN -> new Route(EventTopics.TICKET_USED, "ticket.used");
            case BOOKING_CANCELLED -> new Route(EventTopics.ORDER_CANCELLED, "order.cancelled");
            case BOOKING_EXPIRED -> new Route(EventTopics.RESERVATION_EXPIRED, "reservation.expired");
            case BOOKING_CREATED -> new Route(EventTopics.ANALYTICS_ORDER, "order.created");
            case RIDE_USED -> new Route(EventTopics.ANALYTICS_ORDER, "attraction.used");
            case REFUND_ISSUED -> new Route(EventTopics.ANALYTICS_ORDER, "refund.issued");
            case MEMBERSHIP_UPGRADED -> new Route(EventTopics.ANALYTICS_ORDER, "customer.segment.changed");
            case COUPON_USED -> new Route(EventTopics.ANALYTICS_ORDER, "coupon.used");
            case PAYMENT_FAILED -> new Route(EventTopics.ANALYTICS_ORDER, "payment.failed");
        };
    }

    private record Route(String topic, String eventType) {}
}
