package com.smartpark.domain.notification.email;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class EmailNotificationWorker {
    private final EmailNotificationService service;
    private final EmailSenderService sender;
    private final EmailNotificationProperties properties;

    @Scheduled(fixedDelayString="${smartpark.notification.email.poll-delay-ms:5000}")
    @SchedulerLock(name = "EmailNotificationWorker_poll", lockAtMostFor = "2m")
    public void poll() {
        if (!properties.isEnabled()) return;
        service.recoverStuck();
        for (Long id : service.eligible()) process(id);
    }

    public void process(Long id) {
        service.claim(id).ifPresent(notification -> {
            long started = System.nanoTime();
            try {
                String messageId = sender.send(notification);
                service.sent(id, messageId);
                log.info("[EMAIL SENT] code={} template={} reference={} durationMs={}",
                        notification.getNotificationCode(), notification.getTemplateCode(),
                        notification.getReferenceId(), (System.nanoTime() - started) / 1_000_000);
            } catch (Exception exception) {
                service.failed(id, exception);
                String errorCode = exception instanceof EmailDeliveryException delivery
                        ? delivery.getErrorCode() : "SMTP_TEMPORARY_ERROR";
                log.warn("[EMAIL FAILED] code={} template={} reference={} errorCode={} category={}",
                        notification.getNotificationCode(), notification.getTemplateCode(),
                        notification.getReferenceId(), errorCode, exception.getClass().getSimpleName());
            }
        });
    }
}
