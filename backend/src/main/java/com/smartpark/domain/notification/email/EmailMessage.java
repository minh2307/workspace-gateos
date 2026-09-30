package com.smartpark.domain.notification.email;

import java.util.Map;

public record EmailMessage(
        String recipient,
        String subject,
        String plainText,
        String html,
        Map<String, byte[]> inlinePngImages
) { }
