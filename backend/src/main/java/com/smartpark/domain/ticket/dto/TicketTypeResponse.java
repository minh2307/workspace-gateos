package com.smartpark.domain.ticket.dto;

import com.smartpark.domain.ticket.entity.TicketType;
import java.math.BigDecimal;

public record TicketTypeResponse(Long id, String name, String description, BigDecimal standardPrice,
                                 TicketType.TicketCategory type, TicketType.TicketTypeStatus status,
                                 Integer totalQuantity, Integer availableQuantity,
                                 Long parkId, String parkCode, String parkName) {
    public static TicketTypeResponse from(TicketType t) { return new TicketTypeResponse(t.getId(), t.getName(), t.getDescription(),
            t.getStandardPrice(), t.getType(), t.getStatus(), t.getTotalQuantity(), t.getAvailableQuantity(),
            t.getPark().getId(), t.getPark().getCode(), t.getPark().getName()); }
}
