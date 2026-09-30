package com.smartpark.domain.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentDto {

    @Data
    public static class PaymentRequest {
        @NotBlank
        private String orderCode;

        @NotBlank
        private String paymentMethodCode; // PAYOS
    }

    @Data
    public static class PaymentResponse {
        private String paymentUrl;
        private String checkoutUrl;
        private Long paymentId;
        private String paymentCode;
        private Long orderCode;
        private String paymentLinkId;
        private String qrCode;
        private String status;
        private BigDecimal amount;
        private String currency;
        private String description;
        private LocalDateTime expiresAt;
        private Account account;
    }

    public record Account(String bin, String accountNumber, String accountName) {
    }
}
