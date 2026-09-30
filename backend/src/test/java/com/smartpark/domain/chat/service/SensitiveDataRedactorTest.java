package com.smartpark.domain.chat.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SensitiveDataRedactorTest {
    @Test void removesPiiAndCredentialsBeforePrompting() {
        String result = new SensitiveDataRedactor().redact("Email a@b.com phone 0912345678 password=hello");
        assertFalse(result.contains("a@b.com"));
        assertFalse(result.contains("0912345678"));
        assertFalse(result.contains("hello"));
        assertTrue(result.contains("REDACTED"));
    }
}
