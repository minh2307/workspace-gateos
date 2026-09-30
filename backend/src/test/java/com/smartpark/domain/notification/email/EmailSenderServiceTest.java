package com.smartpark.domain.notification.email;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EmailSenderServiceTest {
    @Test
    void templateEscapesUserDataAndHasPlainTextFallback() {
        EmailTemplateRenderer renderer = new EmailTemplateRenderer();
        Map<String, String> values = Map.of(
                "customerName", "A <B>", "ttlMinutes", "10", "otp", "123456",
                "supportEmail", "support@example.test"
        );
        String html = renderer.html("password-reset", values);
        String text = renderer.text("password-reset", values);
        assertThat(html).contains("A &lt;B&gt;", "123456", "10").doesNotContain("A <B>");
        assertThat(text).contains("A <B>", "123456").doesNotContain("http");
    }
}
