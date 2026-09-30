package com.smartpark.domain.ticket.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.entity.TicketType;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class TicketResponseSerializationTest {
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void minimalTicketDtoDoesNotExposeInternalOrCustomerFields() throws Exception {
        Ticket ticket = Ticket.builder()
                .id(99L).customer(Customer.builder().id(77L).userId(55L).phone("090-secret").build())
                .ticketType(TicketType.builder().name("Adult")
                        .park(Park.builder().id(8L).code("PARK-A").name("Park A").build()).build())
                .ticketCode("SAFE-CODE").validDate(LocalDate.of(2026, 7, 14))
                .status(Ticket.TicketStatus.PAID).build();

        String json = objectMapper.writeValueAsString(TicketResponse.from(ticket));

        assertThat(json).contains("SAFE-CODE", "PARK-A", "Adult")
                .doesNotContain("090-secret", "customer", "userId", "orderItemId", "createdAt", "\"id\"");
    }
}
