package com.smartpark.domain.notification.email;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.PasswordResetTokenRepository;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.repository.PaymentRepository;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class EmailNotificationService {
    public static final String TICKET_CONFIRMATION_TEMPLATE = "TICKET_CONFIRMATION";
    public static final String PASSWORD_RESET_TEMPLATE = "PASSWORD_RESET";
    public static final String PASSWORD_CHANGED_TEMPLATE = "PASSWORD_CHANGED";
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final EmailNotificationRepository repository;
    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final EmailNotificationProperties properties;
    private final EmailSensitiveDataCipher cipher;
    private final ObjectMapper objectMapper;
    private final PasswordResetTokenRepository passwordResetTokens;

    @Transactional
    public EmailNotification enqueuePaymentConfirmation(Order order) {
        User user = userRepository.findById(order.getCustomer().getUserId()).orElse(null);
        List<Ticket> tickets = ticketRepository.findByOrderCode(order.getOrderCode());
        List<Map<String, Object>> ticketData = tickets.stream().map(ticket -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("ticketCode", ticket.getTicketCode());
            data.put("ticketType", ticket.getTicketType().getName());
            data.put("park", ticket.getTicketType().getPark().getName());
            data.put("validDate", ticket.getValidDate().toString());
            data.put("quantity", 1);
            return data;
        }).toList();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("customerName", order.getCustomer().getFullName());
        payload.put("orderId", order.getId());
        payload.put("orderCode", order.getOrderCode());
        payload.put("total", order.getTotalAmount());
        payload.put("tickets", ticketData);
        payload.put("paymentTime", paymentRepository.findFirstByOrderId(order.getId())
                .map(payment -> payment.getPaymentTime() == null ? LocalDateTime.now() : payment.getPaymentTime())
                .orElse(LocalDateTime.now()).toString());
        return enqueue(user, "TICKET_CONFIRMATION:" + order.getId(),
                "SmartPark - Vé cho đơn " + order.getOrderCode(), TICKET_CONFIRMATION_TEMPLATE,
                "ORDER", String.valueOf(order.getId()), payload);
    }

    @Transactional
    public EmailNotification enqueuePasswordResetOtp(User user, String rawOtp, Long resetTokenId, int ttlMinutes) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("customerName", user.getUsername());
        payload.put("ttlMinutes", ttlMinutes);
        payload.put("otpCiphertext", cipher.encrypt(rawOtp));
        return enqueue(user, "PASSWORD_RESET_OTP:" + resetTokenId,
                "SmartPark - Mã xác nhận đặt lại mật khẩu", PASSWORD_RESET_TEMPLATE,
                "PASSWORD_RESET_OTP", String.valueOf(resetTokenId), payload);
    }

    @Transactional
    public EmailNotification enqueuePasswordChanged(User user, Long resetTokenId) {
        return enqueue(user, "PASSWORD_CHANGED:" + resetTokenId,
                "Mật khẩu SmartPark của bạn đã được thay đổi", PASSWORD_CHANGED_TEMPLATE,
                "PASSWORD_RESET_TOKEN", String.valueOf(resetTokenId), Map.of("customerName", user.getUsername()));
    }

    @Transactional
    public EmailNotification enqueueDiagnostic(String recipient) {
        String normalized = recipient.trim().toLowerCase(Locale.ROOT);
        Map<String, Object> payload = Map.of("customerName", "SMTP diagnostics");
        EmailNotification notification = EmailNotification.builder()
                .notificationCode("EML-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
                .businessKey("SMTP_TEST:" + UUID.randomUUID())
                .recipient(normalized)
                .subject("SmartPark SMTP test")
                .templateCode(PASSWORD_CHANGED_TEMPLATE)
                .referenceType("SMTP_TEST")
                .referenceId("ADMIN")
                .payloadJson(json(payload))
                .maxRetry(properties.getMaxRetry())
                .status(EmailNotification.Status.QUEUED)
                .build();
        return repository.save(notification);
    }

    private EmailNotification enqueue(User user, String businessKey, String subject, String template,
                                      String referenceType, String referenceId, Map<String, Object> payload) {
        Optional<EmailNotification> existing = repository.findByBusinessKey(businessKey);
        if (existing.isPresent()) return existing.get();
        String recipient = user == null || user.getEmail() == null ? "" : user.getEmail().trim().toLowerCase(Locale.ROOT);
        boolean valid = user != null && user.getStatus() == User.UserStatus.ACTIVE && EMAIL.matcher(recipient).matches();
        EmailNotification notification = EmailNotification.builder()
                .notificationCode("EML-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase())
                .businessKey(businessKey).recipient(recipient).subject(subject).templateCode(template)
                .referenceType(referenceType).referenceId(referenceId).payloadJson(json(payload))
                .maxRetry(properties.getMaxRetry()).status(valid ? EmailNotification.Status.QUEUED : EmailNotification.Status.FAILED)
                .lastError(valid ? null : "Recipient is missing, inactive or invalid")
                .lastErrorCode(valid ? null : "RECIPIENT_INVALID").build();
        try {
            return repository.save(notification);
        } catch (DataIntegrityViolationException duplicate) {
            return repository.findByBusinessKey(businessKey).orElseThrow(() -> duplicate);
        }
    }

    @Transactional
    public Optional<EmailNotification> claim(Long id) {
        EmailNotification email = repository.findByIdForUpdate(id).orElse(null);
        LocalDateTime now = LocalDateTime.now();
        boolean retryReady = email != null && email.getStatus() == EmailNotification.Status.RETRY
                && email.getNextAttemptAt() != null && !email.getNextAttemptAt().isAfter(now);
        if (email == null || !(email.getStatus() == EmailNotification.Status.QUEUED || retryReady)) return Optional.empty();
        email.setStatus(EmailNotification.Status.PROCESSING);
        email.setProcessingStartedAt(now);
        email.setAttempts(email.getAttempts() + 1);
        return Optional.of(email);
    }

    @Transactional
    public void sent(Long id, String providerMessageId) {
        EmailNotification email = repository.findByIdForUpdate(id).orElseThrow();
        if (email.getStatus() != EmailNotification.Status.PROCESSING) return;
        email.setStatus(EmailNotification.Status.SENT);
        email.setSentAt(LocalDateTime.now());
        email.setProviderMessageId(trim(providerMessageId, 255));
        email.setProcessingStartedAt(null);
        email.setNextAttemptAt(null);
        email.setLastError(null);
        email.setLastErrorCode(null);
        markPasswordResetOtp(email, true);
    }

    @Transactional
    public void failed(Long id, Exception error) {
        EmailNotification email = repository.findByIdForUpdate(id).orElseThrow();
        if (email.getStatus() != EmailNotification.Status.PROCESSING) return;
        boolean retryable = !(error instanceof EmailDeliveryException delivery) || delivery.isRetryable();
        String code = error instanceof EmailDeliveryException delivery ? delivery.getErrorCode() : "SMTP_TEMPORARY_ERROR";
        email.setProcessingStartedAt(null);
        email.setLastError(sanitize(error));
        email.setLastErrorCode(code);
        if (!retryable || email.getAttempts() >= email.getMaxRetry()) {
            email.setStatus(EmailNotification.Status.FAILED);
            email.setNextAttemptAt(null);
            markPasswordResetOtp(email, false);
        } else {
            email.setStatus(EmailNotification.Status.RETRY);
            List<Long> delays = properties.getRetryDelaysSeconds();
            int delayIndex = Math.min(Math.max(0, email.getAttempts() - 1), delays.size() - 1);
            email.setNextAttemptAt(LocalDateTime.now().plusSeconds(delays.get(delayIndex)));
        }
    }

    @Transactional
    public int recoverStuck() {
        int count = 0;
        for (Long id : repository.findStuckIds(LocalDateTime.now().minusMinutes(properties.getProcessingTimeoutMinutes()),
                PageRequest.of(0, properties.getBatchSize()))) {
            EmailNotification email = repository.findByIdForUpdate(id).orElse(null);
            if (email != null && email.getStatus() == EmailNotification.Status.PROCESSING) {
                email.setStatus(EmailNotification.Status.RETRY);
                email.setNextAttemptAt(LocalDateTime.now());
                email.setProcessingStartedAt(null);
                email.setLastError("Recovered stale PROCESSING claim");
                email.setLastErrorCode("STALE_CLAIM_RECOVERED");
                count++;
            }
        }
        return count;
    }

    @Transactional
    public EmailNotification manualRetry(String code) {
        EmailNotification email = repository.findByNotificationCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("EmailNotification", code));
        if (email.getStatus() != EmailNotification.Status.FAILED) {
            throw new ConflictException("EMAIL_NOT_RETRYABLE", "Only FAILED email can be retried");
        }
        email.setStatus(EmailNotification.Status.RETRY);
        email.setNextAttemptAt(LocalDateTime.now());
        email.setManualRetryCount(email.getManualRetryCount() + 1);
        return email;
    }

    @Transactional(readOnly = true)
    public Page<EmailNotification> findAll(Pageable pageable) { return repository.findAll(pageable); }
    @Transactional(readOnly = true)
    public EmailNotification findByCode(String code) { return repository.findByNotificationCode(code)
            .orElseThrow(() -> new ResourceNotFoundException("EmailNotification", code)); }
    public List<Long> eligible() { return repository.findEligibleIds(LocalDateTime.now(), PageRequest.of(0, properties.getBatchSize())); }
    public long count(EmailNotification.Status status) { return repository.countByStatus(status); }
    public LocalDateTime lastSuccessfulSendAt() { return repository.findFirstByStatusOrderBySentAtDesc(EmailNotification.Status.SENT)
            .map(EmailNotification::getSentAt).orElse(null); }

    private String json(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }

    private void markPasswordResetOtp(EmailNotification email, boolean sent) {
        if (!"PASSWORD_RESET_OTP".equals(email.getReferenceType())) return;
        try {
            Long otpId = Long.valueOf(email.getReferenceId());
            if (sent) passwordResetTokens.markSent(otpId);
            else passwordResetTokens.markFailed(otpId);
        } catch (NumberFormatException ignored) {
            // Keep delivery handling resilient even if an old malformed notification exists.
        }
    }

    private String sanitize(Exception error) {
        String message = error.getClass().getSimpleName() + ": " + String.valueOf(error.getMessage());
        message = message.replaceAll("(?i)(password|secret|token|credential)(\\s*[=:]\\s*)[^ ,;]+", "$1$2***");
        message = message.replaceAll("https?://[^\\s]+", "[URL_REDACTED]");
        return trim(message, 500);
    }

    private String trim(String value, int max) {
        return value == null ? null : value.substring(0, Math.min(max, value.length()));
    }
}
