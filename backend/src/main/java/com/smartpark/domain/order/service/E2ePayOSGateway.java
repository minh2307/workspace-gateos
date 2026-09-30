package com.smartpark.domain.order.service;

import com.smartpark.config.PayOSConfig;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import vn.payos.PayOS;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.v2.paymentRequests.PaymentLinkStatus;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;
import vn.payos.model.v2.paymentRequests.PaymentLink;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Deterministic provider boundary for the isolated E2E profile. Production and
 * every non-E2E profile continue to use the official PayOS SDK gateway.
 */
@Component
@Profile("e2e")
public class E2ePayOSGateway extends PayOSGateway {

    public E2ePayOSGateway(PayOS payOS, PayOSConfig config) {
        super(payOS, config);
    }

    @Override
    public CreatePaymentLinkResponse create(long orderCode, long amount, String description, long expiresAt) {
        return CreatePaymentLinkResponse.builder()
                .bin("970422")
                .accountNumber("0000000000")
                .accountName("SMARTPARK E2E")
                .orderCode(orderCode)
                .amount(amount)
                .description(description)
                .currency("VND")
                .paymentLinkId("e2e-link-" + orderCode)
                .status(PaymentLinkStatus.PENDING)
                .checkoutUrl("https://pay.payos.vn/web/e2e-" + orderCode)
                .qrCode("SMARTPARK-E2E-PAYOS-" + orderCode + "-" + amount)
                .expiredAt(expiresAt)
                .build();
    }

    @Override
    public WebhookData verify(Webhook webhook) {
        // Keep payment-link creation deterministic in the isolated E2E profile,
        // but always delegate webhook canonicalization and signature verification
        // to the official PayOS SDK. This lets runtime tests exercise the real
        // verification boundary with a test checksum key.
        return super.verify(webhook);
    }

    @Override
    public PaymentLink cancel(long orderCode, String reason) {
        String now = LocalDateTime.now().toString();
        return PaymentLink.builder()
                .id("e2e-link-" + orderCode)
                .orderCode(orderCode)
                .amount(0L)
                .amountPaid(0L)
                .amountRemaining(0L)
                .status(PaymentLinkStatus.CANCELLED)
                .createdAt(now)
                .transactions(List.of())
                .cancellationReason(reason)
                .canceledAt(now)
                .build();
    }
}
