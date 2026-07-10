package com.smartpark.domain.bi.service;

import com.smartpark.domain.bi.entity.AnalyticsEvent;
import com.smartpark.domain.bi.entity.AnalyticsDeadLetter;
import com.smartpark.domain.bi.repository.AnalyticsEventRepository;
import com.smartpark.domain.bi.repository.AnalyticsDeadLetterRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class AnalyticsDlqIntegrationTest {

    @Autowired
    private AnalyticsEventRepository analyticsEventRepository;

    @Autowired
    private AnalyticsDeadLetterRepository dlqRepository;

    @Autowired
    private EventFlushScheduler scheduler;

    @Autowired
    private DlqService dlqService;

    @Test
    @Transactional
    void shouldMoveToDlq_WhenRetryExceeded() {
        // Arrange
        AnalyticsEvent event = new AnalyticsEvent();
        event.setEventType(AnalyticsEvent.EventType.TICKET_PURCHASED);
        event.setUserId(100L);
        event.setReferenceType("Ticket");
        event.setReferenceId(1L);
        event.setRetryCount(3); // Exceeds limit
        event.setSynced(false);
        analyticsEventRepository.saveAndFlush(event);

        // Act
        scheduler.flushPendingEvents();

        // Assert
        List<AnalyticsEvent> events = analyticsEventRepository.findAll();
        assertThat(events).isEmpty(); // Moved to DLQ

        List<AnalyticsDeadLetter> dlqEvents = dlqRepository.findAll();
        assertThat(dlqEvents).hasSize(1);
        
        AnalyticsDeadLetter dlqEvent = dlqEvents.get(0);
        assertThat(dlqEvent.getEventId()).isEqualTo(event.getEventId());
        
        // Test Requeue
        boolean requeued = dlqService.requeueEvent(dlqEvent.getId());
        assertThat(requeued).isTrue();
        
        assertThat(dlqRepository.findAll()).isEmpty();
        
        List<AnalyticsEvent> restoredEvents = analyticsEventRepository.findAll();
        assertThat(restoredEvents).hasSize(1);
        assertThat(restoredEvents.get(0).getRetryCount()).isEqualTo(0);
    }
}
