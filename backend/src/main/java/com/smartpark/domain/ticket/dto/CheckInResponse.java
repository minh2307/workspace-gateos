package com.smartpark.domain.ticket.dto;

import com.smartpark.domain.ticket.entity.CheckIn;

import java.time.LocalDateTime;

public record CheckInResponse(String ticketCode, LocalDateTime checkInTime, String status) {
    public static CheckInResponse from(CheckIn checkIn) {
        return new CheckInResponse(checkIn.getTicket().getTicketCode(), checkIn.getCheckInTime(),
                checkIn.getTicket().getStatus().name());
    }
}
