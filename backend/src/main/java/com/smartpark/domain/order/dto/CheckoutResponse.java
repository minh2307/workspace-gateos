package com.smartpark.domain.order.dto;

import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.Payment;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class CheckoutResponse {
    private Long orderId;
    private String orderCode;
    private Long payosOrderCode;
    private Long paymentId;
    private String paymentCode;
    private String paymentUrl;
    private String checkoutUrl;
    private String paymentLinkId;
    private String qrCode;
    private Order.OrderStatus orderStatus;
    private Payment.PaymentStatus paymentStatus;
    private LocalDateTime reservationExpiresAt;
    private LocalDateTime expiresAt;
    private String currency;
    private String description;
    private PaymentDto.Account account;
    private BigDecimal subtotal;
    private BigDecimal discount;
    private BigDecimal total;
    private List<Item> items;

    @Data @Builder
    public static class Item {
        private Long ticketTypeId;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal totalPrice;
    }
}
