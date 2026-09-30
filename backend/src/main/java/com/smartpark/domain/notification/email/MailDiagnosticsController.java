package com.smartpark.domain.notification.email;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.audit.entity.AuditLog;
import com.smartpark.domain.audit.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/admin/mail")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class MailDiagnosticsController {
    private final EmailNotificationService service;
    private final EmailNotificationProperties notificationProperties;
    private final MailProperties mailProperties;
    private final EmailTransport transport;
    private final AuditLogService auditLogService;
    private final AtomicLong lastTestAt = new AtomicLong(0);

    @Value("${MAIL_TEST_ENABLED:false}")
    private boolean testEnabled;
    @Value("${MAIL_TEST_RECIPIENT_ALLOWLIST:}")
    private String testRecipientAllowlist;

    @Value("${spring.mail.properties.mail.smtp.auth:false}")
    private boolean auth;
    @Value("${spring.mail.properties.mail.smtp.starttls.enable:false}")
    private boolean startTls;

    @GetMapping("/diagnostics")
    public ResponseEntity<ApiResponse<Diagnostics>> diagnostics() {
        return ResponseEntity.ok(ApiResponse.success(new Diagnostics(
                notificationProperties.isEnabled(), transport.name(), mailProperties.getHost(), mailProperties.getPort(),
                auth, startTls,
                notificationProperties.getFrom() != null && !notificationProperties.getFrom().isBlank(),
                service.count(EmailNotification.Status.QUEUED), service.count(EmailNotification.Status.RETRY),
                service.count(EmailNotification.Status.FAILED), service.lastSuccessfulSendAt()
        )));
    }

    @PostMapping("/test")
    public ResponseEntity<ApiResponse<TestMailResponse>> sendTest(@RequestBody TestMailRequest request,
                                                                    HttpServletRequest httpRequest) {
        if (!testEnabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "SMTP test mail is disabled");
        }
        String recipient = request == null || request.recipient() == null
                ? "" : request.recipient().trim().toLowerCase(Locale.ROOT);
        boolean allowed = Arrays.stream(testRecipientAllowlist.split(","))
                .map(String::trim).map(value -> value.toLowerCase(Locale.ROOT))
                .anyMatch(value -> !value.isBlank() && value.equals(recipient));
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Recipient is not in the SMTP test allowlist");
        }
        long now = System.currentTimeMillis();
        if (now - lastTestAt.get() < 60_000 || !lastTestAt.compareAndSet(lastTestAt.get(), now)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "SMTP test rate limit exceeded");
        }
        EmailNotification queued = service.enqueueDiagnostic(recipient);
        auditLogService.create(AuditLog.builder()
                .action("SMTP_TEST_EMAIL_QUEUED")
                .targetTable("email_notifications")
                .recordId(queued.getId())
                .newValues("{\"recipient\":\"" + mask(recipient) + "\"}")
                .ipAddress(httpRequest.getRemoteAddr())
                .build());
        return ResponseEntity.accepted().body(ApiResponse.success(
                new TestMailResponse(queued.getNotificationCode(), queued.getStatus().name())));
    }

    public record Diagnostics(boolean enabled, String transport, String host, Integer port,
                              boolean authenticationEnabled, boolean startTlsEnabled, boolean fromConfigured,
                              long queued, long retrying, long failed, LocalDateTime lastSuccessfulSendAt) { }
    public record TestMailRequest(String recipient) { }
    public record TestMailResponse(String notificationCode, String status) { }

    private String mask(String email) {
        String[] parts = email.split("@", 2);
        return parts.length == 2 ? parts[0].substring(0, Math.min(1, parts[0].length())) + "***@" + parts[1] : "***";
    }
}
