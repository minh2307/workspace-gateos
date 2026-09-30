package com.smartpark.domain.order.dto;

import com.smartpark.domain.order.entity.Refund;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundResponse(String refundCode, String paymentCode, BigDecimal amount, String reason,
                             Refund.RefundStatus status, LocalDateTime createdAt) {
    public static RefundResponse from(Refund r) { return new RefundResponse("REF-" + r.getId(),
            "PAY-" + r.getPayment().getId(), r.getAmount(), r.getReason(), r.getStatus(), r.getCreatedAt()); }
}
