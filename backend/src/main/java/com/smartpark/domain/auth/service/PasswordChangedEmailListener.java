package com.smartpark.domain.auth.service;

import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.notification.email.EmailNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class PasswordChangedEmailListener {
    private final UserRepository users;
    private final EmailNotificationService emails;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void enqueueAfterCommit(PasswordChangedEvent event) {
        try {
            users.findById(event.userId())
                    .ifPresent(user -> emails.enqueuePasswordChanged(user, event.resetTokenId()));
        } catch (Exception exception) {
            log.error("[PASSWORD CHANGED EMAIL QUEUE FAILED] userId={} category={}",
                    event.userId(), exception.getClass().getSimpleName());
        }
    }
}
