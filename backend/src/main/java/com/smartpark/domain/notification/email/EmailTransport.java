package com.smartpark.domain.notification.email;

public interface EmailTransport {
    String send(EmailMessage message);
    String name();
}
