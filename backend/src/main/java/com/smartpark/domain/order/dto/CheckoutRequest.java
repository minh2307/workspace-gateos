package com.smartpark.domain.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class CheckoutRequest {

    private String fullName;
    
    @NotBlank
    private String phone;
    
    private String email;
    
    @NotBlank
    private String paymentMethod; // PAYOS
    
    @NotEmpty
    private List<CheckoutItem> items;

    @Data
    public static class CheckoutItem {
        private Long ticketTypeId;
        private int quantity;
        private LocalDate date;
    }
}
