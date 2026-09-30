package com.smartpark.domain.ticket.dto;

import com.smartpark.domain.ticket.entity.Ticket;

import java.time.LocalDate;

public record TicketResponse(
        String ticketCode,
        String ticketType,
        LocalDate visitDate,
        String parkCode,
        String parkName,
        Ticket.TicketStatus status
) {
    public static TicketResponse from(Ticket ticket) {
        return new TicketResponse(ticket.getTicketCode(), ticket.getTicketType().getName(), ticket.getValidDate(),
                ticket.getTicketType().getPark().getCode(), ticket.getTicketType().getPark().getName(), ticket.getStatus());
    }
}
