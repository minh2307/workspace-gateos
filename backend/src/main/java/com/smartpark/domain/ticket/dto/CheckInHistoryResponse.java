package com.smartpark.domain.ticket.dto;

import com.smartpark.domain.ticket.entity.CheckIn;
import java.time.LocalDateTime;

public record CheckInHistoryResponse(String ticketCode, String ticketType, String parkCode, String parkName,
                                     LocalDateTime checkInTime, String scannerId) {
    public static CheckInHistoryResponse from(CheckIn value) {
        var ticket = value.getTicket();
        var park = ticket.getTicketType().getPark();
        return new CheckInHistoryResponse(ticket.getTicketCode(), ticket.getTicketType().getName(), park.getCode(),
                park.getName(), value.getCheckInTime(), value.getScannerId());
    }
}
