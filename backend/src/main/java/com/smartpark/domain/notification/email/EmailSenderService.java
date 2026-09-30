package com.smartpark.domain.notification.email;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service @RequiredArgsConstructor
public class EmailSenderService {
    private final EmailComposer composer;
    private final EmailTransport transport;
    public String send(EmailNotification notification) {
        return transport.send(composer.compose(notification));
    }
}
