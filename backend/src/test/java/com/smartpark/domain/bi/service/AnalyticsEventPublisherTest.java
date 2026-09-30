package com.smartpark.domain.bi.service;

import com.smartpark.domain.bi.entity.AnalyticsEvent;
import com.smartpark.event.EventTopics;
import com.smartpark.event.outbox.OutboxService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AnalyticsEventPublisherTest {
    private final OutboxService outbox = mock(OutboxService.class);
    private final AnalyticsEventPublisher publisher = new AnalyticsEventPublisher(outbox);

    @Test
    void routesCheckInToTicketUsedTransactionalOutboxTopic() {
        publisher.publish(AnalyticsEvent.EventType.CHECK_IN, 7L, "Ticket", 9L,
                null, Map.of("ticketCode", "T-9"));

        verify(outbox).append(eq(EventTopics.TICKET_USED), eq("ticket.used"), eq("Ticket"), eq(9L),
                argThat(payload -> payload.get("customerId").equals(7L)
                        && payload.get("ticketCode").equals("T-9")
                        && payload.containsKey("occurredAt")));
    }

    @Test
    void routesCancellationExpirationAndPaymentToCanonicalTopics() {
        publisher.publish(AnalyticsEvent.EventType.BOOKING_CANCELLED, 1L, "Booking", 2L);
        publisher.publish(AnalyticsEvent.EventType.BOOKING_EXPIRED, null, "Booking", 3L);
        publisher.publish(AnalyticsEvent.EventType.PAYMENT_COMPLETED, 1L, "Booking", 4L,
                BigDecimal.TEN, Map.of("paymentId", "P-4"));

        verify(outbox).append(eq(EventTopics.ORDER_CANCELLED), eq("order.cancelled"), eq("Booking"), eq(2L), argThat(Map.class::isInstance));
        verify(outbox).append(eq(EventTopics.RESERVATION_EXPIRED), eq("reservation.expired"), eq("Booking"), eq(3L), argThat(Map.class::isInstance));
        verify(outbox).append(eq(EventTopics.PAYMENT_SUCCESS), eq("payment.success"), eq("Booking"), eq(4L),
                argThat(payload -> BigDecimal.TEN.equals(payload.get("amount"))));
    }
}
