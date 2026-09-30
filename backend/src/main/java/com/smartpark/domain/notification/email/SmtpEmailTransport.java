package com.smartpark.domain.notification.email;

import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
@RequiredArgsConstructor
public class SmtpEmailTransport implements EmailTransport {
    private final JavaMailSender mailSender;
    private final EmailNotificationProperties properties;

    @Override
    public String send(EmailMessage message) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, StandardCharsets.UTF_8.name());
            helper.setFrom(new InternetAddress(properties.getFrom(), properties.getFromName(), StandardCharsets.UTF_8.name()));
            helper.setTo(message.recipient());
            if (properties.getReplyTo() != null && !properties.getReplyTo().isBlank()) {
                helper.setReplyTo(properties.getReplyTo());
            }
            helper.setSubject(message.subject());
            helper.setText(message.plainText(), message.html());
            for (var image : message.inlinePngImages().entrySet()) {
                helper.addInline(image.getKey(), new ByteArrayResource(image.getValue()), "image/png");
            }
            mailSender.send(mime);
            return mime.getMessageID();
        } catch (MailAuthenticationException | AuthenticationFailedException exception) {
            throw new EmailDeliveryException("SMTP_AUTH_FAILED", false, "SMTP authentication failed", exception);
        } catch (SendFailedException exception) {
            throw new EmailDeliveryException("SMTP_RECIPIENT_REJECTED", false, "SMTP recipient rejected", exception);
        } catch (MailSendException exception) {
            throw new EmailDeliveryException("SMTP_SEND_FAILED", true, "SMTP send failed", exception);
        } catch (MessagingException exception) {
            throw new EmailDeliveryException("SMTP_PROTOCOL_ERROR", true, "SMTP protocol error", exception);
        } catch (Exception exception) {
            throw new EmailDeliveryException("EMAIL_CONFIGURATION_ERROR", false, "Email transport configuration error", exception);
        }
    }

    @Override
    public String name() {
        return "smtp";
    }
}
