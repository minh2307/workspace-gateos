package com.smartpark.domain.chat.service;

import org.springframework.stereotype.Component;
import java.util.regex.Pattern;

@Component
public class SensitiveDataRedactor {
    private static final Pattern EMAIL = Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:\\+?84|0)(?:[ .-]?\\d){9,10}(?!\\d)");
    private static final Pattern JWT = Pattern.compile("\\beyJ[a-zA-Z0-9_-]{10,}\\.[a-zA-Z0-9_-]{10,}\\.[a-zA-Z0-9_-]{10,}\\b");
    private static final Pattern SECRET = Pattern.compile("(?i)\\b(password|secret|api[_ -]?key|token|jwt)\\s*[:=]\\s*\\S+");

    public String redact(String input) {
        String value = EMAIL.matcher(input).replaceAll("[REDACTED_EMAIL]");
        value = PHONE.matcher(value).replaceAll("[REDACTED_PHONE]");
        value = JWT.matcher(value).replaceAll("[REDACTED_TOKEN]");
        return SECRET.matcher(value).replaceAll("$1=[REDACTED]");
    }
}
