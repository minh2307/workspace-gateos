package com.smartpark.domain.ticket.dto;

import com.smartpark.domain.ticket.entity.TicketType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record TicketTypeRequest(
        @NotNull Long parkId,
        @NotBlank String name,
        String description,
        @NotNull @DecimalMin("0.00") BigDecimal standardPrice,
        @NotNull TicketType.TicketCategory type,
        @NotNull Integer totalQuantity,
        Integer availableQuantity,
        TicketType.TicketTypeStatus status
) {}
