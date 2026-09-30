package com.smartpark.domain.notification.email;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailNotificationWorkerTest {
    @Mock EmailNotificationService service;
    @Mock EmailSenderService sender;
    EmailNotificationProperties properties;
    EmailNotificationWorker worker;

    @BeforeEach
    void setUp() {
        properties = new EmailNotificationProperties();
        properties.setEnabled(true);
        worker = new EmailNotificationWorker(service, sender, properties);
    }

    @Test
    void pollClaimsEligibleQueuedNotificationAndMarksSmtpSuccess() {
        EmailNotification notification = notification();
        when(service.eligible()).thenReturn(List.of(41L));
        when(service.claim(41L)).thenReturn(Optional.of(notification));
        when(sender.send(notification)).thenReturn("provider-message-id");

        worker.poll();

        verify(service).recoverStuck();
        verify(service).sent(41L, "provider-message-id");
        verify(service, never()).failed(anyLong(), any());
    }

    @Test
    void smtpFailureIsDelegatedToRetryLifecycle() {
        EmailNotification notification = notification();
        EmailDeliveryException failure = new EmailDeliveryException(
                "SMTP_SEND_FAILED", true, "SMTP send failed", null);
        when(service.claim(41L)).thenReturn(Optional.of(notification));
        when(sender.send(notification)).thenThrow(failure);

        worker.process(41L);

        verify(service).failed(41L, failure);
        verify(service, never()).sent(anyLong(), anyString());
    }

    private EmailNotification notification() {
        return EmailNotification.builder()
                .id(41L)
                .notificationCode("EML-TEST")
                .templateCode("PASSWORD_RESET")
                .referenceId("77")
                .build();
    }
}
