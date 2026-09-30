package com.smartpark.domain.order.service;

import com.smartpark.config.PayOSConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import vn.payos.PayOS;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;
import vn.payos.model.v2.paymentRequests.PaymentLink;

@Component
@Profile("!e2e")
@RequiredArgsConstructor
public class PayOSGateway {
    private final PayOS payOS;
    private final PayOSConfig config;

    public CreatePaymentLinkResponse create(long orderCode, long amount, String description, long expiresAt) {
        CreatePaymentLinkRequest request = CreatePaymentLinkRequest.builder()
                .orderCode(orderCode).amount(amount).description(description)
                .cancelUrl(config.getCancelUrl()).returnUrl(config.getReturnUrl())
                .expiredAt(expiresAt).build();
        return payOS.paymentRequests().create(request);
    }

    /** Uses the official SDK so canonicalization/signature rules stay provider-owned. */
    public WebhookData verify(Webhook webhook) {
        return payOS.webhooks().verify(webhook);
    }

    public PaymentLink cancel(long orderCode, String reason) {
        return payOS.paymentRequests().cancel(orderCode, reason);
    }
}
