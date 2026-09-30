package com.smartpark.config;

import com.smartpark.domain.notification.email.EmailNotificationProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmtpMailConfigurationValidatorTest {

    @Test
    void acceptsCompleteGmailConfigurationWithSixteenCharacterAppPassword() {
        SmtpMailConfigurationValidator validator = validator("abcdefghijklmnop");

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsGmailPasswordWithWrongLengthOrWhitespace() {
        assertThatThrownBy(() -> validator("seventeen-char-key").validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exactly 16 characters without spaces");
        assertThatThrownBy(() -> validator("abcd efgh ijkl mnop").validate())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exactly 16 characters without spaces");
    }

    private SmtpMailConfigurationValidator validator(String password) {
        MailProperties mail = new MailProperties();
        mail.setHost("smtp.gmail.com");
        mail.setPort(587);
        mail.setUsername("sender@example.test");
        mail.setPassword(password);
        EmailNotificationProperties notification = new EmailNotificationProperties();
        notification.setEnabled(true);
        notification.setFrom("sender@example.test");
        SmtpMailConfigurationValidator validator = new SmtpMailConfigurationValidator(mail, notification);
        ReflectionTestUtils.setField(validator, "mailEnabled", true);
        return validator;
    }
}
