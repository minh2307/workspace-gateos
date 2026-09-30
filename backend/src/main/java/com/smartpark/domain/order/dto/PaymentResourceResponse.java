package com.smartpark.domain.order.dto;

import com.smartpark.domain.order.entity.Payment;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResourceResponse(Long paymentId, String paymentCode, Long orderId, String orderCode,
                                      Long payosOrderCode, String method,
                                      BigDecimal amount, String currency, Payment.PaymentStatus status,
                                      String checkoutUrl, String paymentLinkId, String qrCode,
                                      String description, PaymentDto.Account account,
                                      LocalDateTime expiresAt, LocalDateTime paidAt) {
    public static PaymentResourceResponse from(Payment p) {
        return new PaymentResourceResponse(p.getId(), p.getPaymentCode(), p.getOrder().getId(), p.getOrder().getOrderCode(),
                p.getPayosOrderCode(), p.getPaymentMethod().getCode(), p.getAmount(), p.getCurrency(), p.getStatus(),
                p.getCheckoutUrl(), p.getPaymentLinkId(), p.getQrCode(), p.getPaymentDescription(),
                new PaymentDto.Account(p.getRecipientBin(), p.getRecipientAccountNumber(), p.getRecipientAccountName()),
                p.getExpiresAt(), p.getPaymentTime());
    }
}
