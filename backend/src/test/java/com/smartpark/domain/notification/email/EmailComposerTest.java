package com.smartpark.domain.notification.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.smartpark.domain.auth.repository.PasswordResetTokenRepository;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailComposerTest {
    @Test
    void ticketEmailUsesTicketCodeQrAndNeverPayosQr() throws Exception {
        EmailNotificationProperties properties = new EmailNotificationProperties();
        properties.setFrontendUrl("https://smartpark.example.test");
        EmailComposer composer = new EmailComposer(new ObjectMapper(), new EmailTemplateRenderer(),
                org.mockito.Mockito.mock(EmailSensitiveDataCipher.class), new TicketQrCodeService(), properties,
                org.mockito.Mockito.mock(PasswordResetTokenRepository.class));
        EmailNotification notification = EmailNotification.builder()
                .recipient("masked@example.test").subject("Vé").templateCode(EmailNotificationService.TICKET_CONFIRMATION_TEMPLATE)
                .payloadJson("""
                        {"customerName":"Khách <A>","orderId":12,"orderCode":"ORD-12","paymentTime":"2030-01-01T10:00:00",
                         "total":125000,"qrCode":"PAYOS-QR-MUST-NOT-APPEAR","tickets":[
                         {"ticketCode":"TICKET-CHECKIN-ABC","ticketType":"Vé ngày","park":"Công viên A","validDate":"2030-01-02"}]}
                        """).build();

        EmailMessage message = composer.compose(notification);

        assertThat(message.html()).contains("ORD-12", "TICKET-CHECKIN-ABC", "Kh&aacute;ch &lt;A&gt;")
                .doesNotContain("PAYOS-QR-MUST-NOT-APPEAR");
        assertThat(message.plainText()).contains("TICKET-CHECKIN-ABC", "Xem vé");
        assertThat(message.inlinePngImages()).hasSize(1);
        byte[] png = message.inlinePngImages().values().iterator().next();
        var image = ImageIO.read(new ByteArrayInputStream(png));
        String decoded = new MultiFormatReader().decode(new BinaryBitmap(
                new HybridBinarizer(new BufferedImageLuminanceSource(image)))).getText();
        assertThat(decoded).isEqualTo("TICKET-CHECKIN-ABC");
    }

    @Test
    void sensitivePayloadCipherNeverStoresPlainToken() {
        EmailNotificationProperties properties = new EmailNotificationProperties();
        properties.setPayloadEncryptionKey("mail-payload-test-key-with-more-than-32-characters");
        EmailSensitiveDataCipher cipher = new EmailSensitiveDataCipher(properties);
        cipher.validate();
        String raw = "secret-reset-token-that-must-not-be-stored";
        String encrypted = cipher.encrypt(raw);
        assertThat(encrypted).startsWith("v1.").doesNotContain(raw);
        assertThat(cipher.decrypt(encrypted)).isEqualTo(raw);
    }

    @Test
    void enabledEmailRejectsMissingOrShortPayloadEncryptionKey() {
        EmailNotificationProperties properties = new EmailNotificationProperties();
        properties.setEnabled(true);
        EmailSensitiveDataCipher cipher = new EmailSensitiveDataCipher(properties);

        assertThatThrownBy(cipher::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAIL_PAYLOAD_ENCRYPTION_KEY");

        properties.setPayloadEncryptionKey("too-short");
        assertThatThrownBy(cipher::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 characters");
    }

    @Test
    void wrongPayloadEncryptionKeyFailsWithoutExposingPlaintext() {
        EmailNotificationProperties originalProperties = new EmailNotificationProperties();
        originalProperties.setPayloadEncryptionKey("original-mail-payload-key-at-least-32-characters");
        String ciphertext = new EmailSensitiveDataCipher(originalProperties).encrypt("sensitive-value");

        EmailNotificationProperties changedProperties = new EmailNotificationProperties();
        changedProperties.setPayloadEncryptionKey("different-mail-payload-key-at-least-32-characters");
        EmailSensitiveDataCipher changedCipher = new EmailSensitiveDataCipher(changedProperties);

        assertThatThrownBy(() -> changedCipher.decrypt(ciphertext))
                .isInstanceOfSatisfying(EmailDeliveryException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo("EMAIL_PAYLOAD_DECRYPT_FAILED");
                    assertThat(error.getMessage()).doesNotContain("sensitive-value");
                });
    }
}
