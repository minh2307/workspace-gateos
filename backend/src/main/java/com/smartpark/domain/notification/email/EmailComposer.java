package com.smartpark.domain.notification.email;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.auth.entity.PasswordResetToken;
import com.smartpark.domain.auth.repository.PasswordResetTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.text.NumberFormat;
import java.util.*;

@Component
@RequiredArgsConstructor
public class EmailComposer {
    private final ObjectMapper objectMapper;
    private final EmailTemplateRenderer renderer;
    private final EmailSensitiveDataCipher cipher;
    private final TicketQrCodeService qrCodes;
    private final EmailNotificationProperties properties;
    private final PasswordResetTokenRepository passwordResetTokens;

    public EmailMessage compose(EmailNotification notification) {
        try {
            Map<String, Object> payload = objectMapper.readValue(notification.getPayloadJson(), new TypeReference<>() { });
            return switch (notification.getTemplateCode()) {
                case EmailNotificationService.PASSWORD_RESET_TEMPLATE -> passwordReset(notification, payload);
                case EmailNotificationService.PASSWORD_CHANGED_TEMPLATE -> passwordChanged(notification, payload);
                case EmailNotificationService.TICKET_CONFIRMATION_TEMPLATE -> ticketConfirmation(notification, payload);
                default -> throw new EmailDeliveryException("EMAIL_TEMPLATE_UNKNOWN", false, "Unknown email template", null);
            };
        } catch (EmailDeliveryException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new EmailDeliveryException("EMAIL_PAYLOAD_INVALID", false, "Email payload is invalid", exception);
        }
    }

    private EmailMessage passwordReset(EmailNotification notification, Map<String, Object> payload) {
        if ("PASSWORD_RESET_OTP".equals(notification.getReferenceType())) {
            Long otpId = parseReferenceId(notification.getReferenceId());
            PasswordResetToken otp = passwordResetTokens.findById(otpId).orElseThrow(() ->
                    new EmailDeliveryException("EMAIL_OTP_MISSING", false, "Password reset OTP is unavailable", null));
            if (otp.getStatus() != PasswordResetToken.Status.PENDING || !otp.getExpiresAt().isAfter(java.time.LocalDateTime.now())) {
                throw new EmailDeliveryException("EMAIL_OTP_INVALIDATED", false, "Password reset OTP is no longer active", null);
            }
        }
        Map<String, String> values = common(payload);
        values.put("otp", cipher.decrypt(value(payload, "otpCiphertext")));
        values.put("ttlMinutes", value(payload, "ttlMinutes"));
        return message(notification, "password-reset", values, Map.of());
    }

    private EmailMessage passwordChanged(EmailNotification notification, Map<String, Object> payload) {
        return message(notification, "password-changed", common(payload), Map.of());
    }

    private EmailMessage ticketConfirmation(EmailNotification notification, Map<String, Object> payload) {
        Map<String, String> values = common(payload);
        values.put("orderCode", value(payload, "orderCode"));
        values.put("paymentTime", value(payload, "paymentTime"));
        values.put("total", money(payload.get("total")));
        values.put("paymentStatus", "Đã thanh toán");
        values.put("orderUrl", frontendUrl() + "/orders/" + value(payload, "orderId"));
        values.put("ticketsUrl", frontendUrl() + "/my-tickets");

        StringBuilder html = new StringBuilder();
        StringBuilder text = new StringBuilder();
        Map<String, byte[]> images = new LinkedHashMap<>();
        Object rawTickets = payload.get("tickets");
        if (!(rawTickets instanceof List<?> tickets) || tickets.isEmpty()) {
            throw new EmailDeliveryException("EMAIL_TICKETS_MISSING", false, "Ticket confirmation contains no tickets", null);
        }
        int index = 0;
        for (Object item : tickets) {
            if (!(item instanceof Map<?, ?> ticket)) continue;
            String code = value(ticket, "ticketCode");
            String cid = "ticket-qr-" + (++index);
            images.put(cid, qrCodes.png(code));
            html.append("<section class=\"ticket\"><div><strong>")
                    .append(HtmlUtils.htmlEscape(value(ticket, "ticketType"))).append("</strong><br>")
                    .append(HtmlUtils.htmlEscape(value(ticket, "park"))).append(" · ")
                    .append(HtmlUtils.htmlEscape(value(ticket, "validDate"))).append("<br>")
                    .append("Mã vé: <code>").append(HtmlUtils.htmlEscape(code)).append("</code></div>")
                    .append("<img src=\"cid:").append(cid).append("\" width=\"220\" height=\"220\" alt=\"QR check-in vé ")
                    .append(HtmlUtils.htmlEscape(code)).append("\"></section>");
            text.append("- ").append(value(ticket, "ticketType")).append(" | ")
                    .append(value(ticket, "park")).append(" | ")
                    .append(value(ticket, "validDate")).append(" | Mã vé: ").append(code).append('\n');
        }
        values.put("ticketCardsHtml", html.toString());
        values.put("ticketLines", text.toString().stripTrailing());
        values.put("ticketCount", String.valueOf(images.size()));
        return message(notification, "ticket-confirmation", values, images);
    }

    private EmailMessage message(EmailNotification notification, String template, Map<String, String> values,
                                 Map<String, byte[]> images) {
        return new EmailMessage(notification.getRecipient(), notification.getSubject(),
                renderer.text(template, values), renderer.html(template, values), images);
    }

    private Map<String, String> common(Map<String, Object> payload) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("customerName", value(payload, "customerName"));
        values.put("supportEmail", properties.getReplyTo());
        return values;
    }

    private String frontendUrl() {
        return properties.getFrontendUrl().replaceAll("/+$", "");
    }

    private String money(Object raw) {
        if (raw == null) return "0 ₫";
        try {
            Number number = raw instanceof Number n ? n : new java.math.BigDecimal(String.valueOf(raw));
            return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(number) + " ₫";
        } catch (Exception ignored) {
            return value(Map.of("value", raw), "value") + " VND";
        }
    }

    private String value(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private Long parseReferenceId(String value) {
        try {
            return Long.valueOf(value);
        } catch (Exception exception) {
            throw new EmailDeliveryException("EMAIL_OTP_REFERENCE_INVALID", false, "Password reset OTP reference is invalid", exception);
        }
    }
}
