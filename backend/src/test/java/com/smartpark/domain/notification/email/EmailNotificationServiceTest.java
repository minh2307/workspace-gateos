package com.smartpark.domain.notification.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.auth.repository.PasswordResetTokenRepository;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.repository.PaymentRepository;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailNotificationServiceTest {
    @Mock EmailNotificationRepository repo;
    @Mock UserRepository users;
    @Mock TicketRepository tickets;
    @Mock PaymentRepository payments;
    @Mock EmailSensitiveDataCipher cipher;
    @Mock PasswordResetTokenRepository passwordResetTokens;
    EmailNotificationProperties props;
    EmailNotificationService service;
    Order order;

    @BeforeEach
    void init() {
        props = new EmailNotificationProperties();
        props.setRetryDelaysSeconds(List.of(1L, 2L));
        service = new EmailNotificationService(repo, users, tickets, payments, props, cipher, new ObjectMapper(), passwordResetTokens);
        Customer customer = Customer.builder().id(2L).userId(3L).fullName("Alice").build();
        order = Order.builder().id(4L).orderCode("ORD-4").customer(customer).totalAmount(BigDecimal.TEN).build();
        lenient().when(payments.findFirstByOrderId(4L)).thenReturn(Optional.empty());
    }

    @Test
    void createsQueuedTicketConfirmationFromAuthoritativeData() {
        User user = User.builder().id(3L).email("Alice@Example.com").status(User.UserStatus.ACTIVE).build();
        Park park = Park.builder().name("Park A").build();
        TicketType type = TicketType.builder().name("Daily").park(park).build();
        Ticket ticket = Ticket.builder().ticketCode("T-1").ticketType(type).validDate(LocalDate.of(2030, 1, 1)).build();
        when(users.findById(3L)).thenReturn(Optional.of(user));
        when(repo.findByBusinessKey("TICKET_CONFIRMATION:4")).thenReturn(Optional.empty());
        when(tickets.findByOrderCode("ORD-4")).thenReturn(List.of(ticket));
        when(repo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        EmailNotification result = service.enqueuePaymentConfirmation(order);

        assertThat(result.getRecipient()).isEqualTo("alice@example.com");
        assertThat(result.getBusinessKey()).isEqualTo("TICKET_CONFIRMATION:4");
        assertThat(result.getStatus()).isEqualTo(EmailNotification.Status.QUEUED);
        assertThat(result.getPayloadJson()).contains("T-1").doesNotContain("qrCode", "password", "accessToken");
    }

    @Test
    void duplicateBusinessKeyReturnsExisting() {
        EmailNotification existing = notification(EmailNotification.Status.QUEUED);
        when(users.findById(3L)).thenReturn(Optional.of(User.builder().email("a@b.com").status(User.UserStatus.ACTIVE).build()));
        when(tickets.findByOrderCode("ORD-4")).thenReturn(List.of());
        when(repo.findByBusinessKey("TICKET_CONFIRMATION:4")).thenReturn(Optional.of(existing));
        assertThat(service.enqueuePaymentConfirmation(order)).isSameAs(existing);
        verify(repo, never()).save(any());
    }

    @Test
    void invalidRecipientFailsQueueItemWithoutFailingBusinessTransaction() {
        when(users.findById(3L)).thenReturn(Optional.empty());
        when(tickets.findByOrderCode("ORD-4")).thenReturn(List.of());
        when(repo.findByBusinessKey("TICKET_CONFIRMATION:4")).thenReturn(Optional.empty());
        when(repo.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        assertThat(service.enqueuePaymentConfirmation(order).getStatus()).isEqualTo(EmailNotification.Status.FAILED);
    }

    @Test
    void temporaryFailureSchedulesRetryAndSanitizesSecret() {
        EmailNotification email = notification(EmailNotification.Status.PROCESSING);
        email.setAttempts(1);
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(email));
        service.failed(1L, new EmailDeliveryException("SMTP_TIMEOUT", true, "smtp password=hidden", null));
        assertThat(email.getStatus()).isEqualTo(EmailNotification.Status.RETRY);
        assertThat(email.getLastError()).doesNotContain("hidden");
        assertThat(email.getLastErrorCode()).isEqualTo("SMTP_TIMEOUT");
    }

    @Test
    void permanentFailureDoesNotRetry() {
        EmailNotification email = notification(EmailNotification.Status.PROCESSING);
        email.setReferenceType("PASSWORD_RESET_OTP");
        email.setReferenceId("42");
        email.setAttempts(1);
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(email));
        service.failed(1L, new EmailDeliveryException("SMTP_AUTH_FAILED", false, "auth failed", null));
        assertThat(email.getStatus()).isEqualTo(EmailNotification.Status.FAILED);
        verify(passwordResetTokens).markFailed(42L);
    }

    @Test
    void smtpOutcomeUpdatesTheRelatedOtpOnlyWhenDeliveryIsFinal() {
        EmailNotification email = notification(EmailNotification.Status.PROCESSING);
        email.setReferenceType("PASSWORD_RESET_OTP");
        email.setReferenceId("42");
        email.setAttempts(1);
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(email));

        service.sent(1L, "provider-id");

        verify(passwordResetTokens).markSent(42L);
    }

    @Test
    void sentRecordCannotBeClaimed() {
        EmailNotification email = notification(EmailNotification.Status.SENT);
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(email));
        assertThat(service.claim(1L)).isEmpty();
    }

    @Test
    void stuckProcessingIsRecovered() {
        EmailNotification email = notification(EmailNotification.Status.PROCESSING);
        when(repo.findStuckIds(any(), any())).thenReturn(List.of(1L));
        when(repo.findByIdForUpdate(1L)).thenReturn(Optional.of(email));
        assertThat(service.recoverStuck()).isOne();
        assertThat(email.getStatus()).isEqualTo(EmailNotification.Status.RETRY);
    }

    @Test
    void manualRetryRejectsSent() {
        EmailNotification email = notification(EmailNotification.Status.SENT);
        when(repo.findByNotificationCode("E-1")).thenReturn(Optional.of(email));
        assertThatThrownBy(() -> service.manualRetry("E-1")).isInstanceOf(ConflictException.class);
    }

    private EmailNotification notification(EmailNotification.Status status) {
        return EmailNotification.builder().id(1L).notificationCode("E-1").businessKey("B-1")
                .recipient("a@b.com").subject("s").templateCode("T").referenceType("ORDER").referenceId("O")
                .payloadJson("{}").status(status).attempts(0).maxRetry(4)
                .processingStartedAt(LocalDateTime.now().minusHours(1)).build();
    }
}
