package com.smartpark.config;

import com.smartpark.domain.notification.email.EmailNotificationProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Prevents an enabled deployment from silently falling back to a local SMTP
 * capture server or from starting with an unusable sender configuration.
 */
@Component
@RequiredArgsConstructor
public class SmtpMailConfigurationValidator {
    private final MailProperties mailProperties;
    private final EmailNotificationProperties notificationProperties;

    @Value("${MAIL_ENABLED:false}")
    private boolean mailEnabled;

    @jakarta.annotation.PostConstruct
    void validate() {
        if (!mailEnabled && !notificationProperties.isEnabled()) {
            return;
        }

        List<String> missing = new ArrayList<>();
        if (blank(mailProperties.getHost()) || isLocalHost(mailProperties.getHost())) {
            missing.add("MAIL_HOST (must be a real SMTP host)");
        }
        if (blank(mailProperties.getUsername())) {
            missing.add("MAIL_USERNAME");
        }
        if (blank(mailProperties.getPassword())) {
            missing.add("MAIL_PASSWORD (Gmail App Password)");
        }
        if (isGmail(mailProperties.getHost()) && !blank(mailProperties.getPassword())
                && (mailProperties.getPassword().length() != 16 || containsWhitespace(mailProperties.getPassword()))) {
            missing.add("MAIL_PASSWORD (Gmail App Password must be exactly 16 characters without spaces)");
        }
        if (blank(notificationProperties.getFrom())) {
            missing.add("MAIL_FROM");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "SMTP email is enabled but required configuration is missing: " + String.join(", ", missing)
                            + ". Configure a new App Password in the local environment; no local SMTP fallback is supported.");
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private boolean isLocalHost(String host) {
        String normalized = host.trim().toLowerCase();
        return normalized.equals("localhost") || normalized.equals("127.0.0.1")
                || normalized.equals("mailhog") || normalized.equals("mailpit");
    }

    private boolean isGmail(String host) {
        return host != null && host.trim().equalsIgnoreCase("smtp.gmail.com");
    }

    private boolean containsWhitespace(String value) {
        return value.chars().anyMatch(Character::isWhitespace);
    }
}
