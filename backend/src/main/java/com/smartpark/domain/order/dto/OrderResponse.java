package com.smartpark.domain.order.dto;

import com.smartpark.domain.order.entity.Order;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(String orderCode, Order.OrderStatus status, BigDecimal subtotal,
                            BigDecimal discount, BigDecimal tax, BigDecimal total, LocalDateTime createdAt,
                            List<Item> items) {
    public record Item(String type, Integer quantity, BigDecimal unitPrice, BigDecimal totalPrice) {}
    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getOrderCode(), o.getStatus(), o.getSubtotal(), o.getDiscountAmount(),
                o.getTaxAmount(), o.getTotalAmount(), o.getCreatedAt(), o.getItems().stream()
                .map(i -> new Item(i.getItemType(), i.getQuantity(), i.getUnitPrice(), i.getTotalPrice())).toList());
    }
}
