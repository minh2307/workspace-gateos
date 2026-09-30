package com.smartpark.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.booking.dto.BookingResponse;
import com.smartpark.domain.booking.entity.Booking;
import com.smartpark.domain.incident.dto.IncidentDto;
import com.smartpark.domain.incident.entity.Incident;
import com.smartpark.domain.membership.dto.MembershipDto;
import com.smartpark.domain.membership.entity.Membership;
import com.smartpark.domain.membership.entity.MembershipTier;
import com.smartpark.domain.order.dto.OrderResponse;
import com.smartpark.domain.order.dto.PaymentResourceResponse;
import com.smartpark.domain.order.entity.*;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.park.entity.Zone;
import com.smartpark.domain.ride.dto.RideDto;
import com.smartpark.domain.ride.entity.Ride;
import com.smartpark.domain.ticket.dto.TicketResponse;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.entity.TicketType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SensitiveDtoSerializationTest {
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private static final String[] FORBIDDEN = {"password", "refreshToken", "jwtSecret", "providerSecret",
            "checksumSecret", "internalSignature", "rawCallback", "createdByInternal", "customer.user"};

    @Test
    void sensitiveResourceDtosExcludeSecretsAndEntityGraphs() throws Exception {
        Park park=Park.builder().id(1L).code("P-A").name("Park A").build();
        Zone zone=Zone.builder().id(2L).code("Z-A").name("Zone A").park(park).build();
        Ride ride=Ride.builder().id(3L).code("R-A").name("Ride A").zone(zone).capacity(20).status(Ride.RideStatus.ACTIVE).build();
        TicketType type=TicketType.builder().name("Adult").park(park).build();
        Order order=Order.builder().id(4L).orderCode("O-A").subtotal(BigDecimal.TEN).totalAmount(BigDecimal.TEN)
                .status(Order.OrderStatus.PAID).items(List.of()).build();
        PaymentMethod method=PaymentMethod.builder().code("TEST").name("Test").build();
        Payment payment=Payment.builder().id(5L).order(order).paymentMethod(method).amount(BigDecimal.TEN).status(Payment.PaymentStatus.SUCCESS).build();
        Booking booking=Booking.builder().id(6L).bookingCode("B-A").status(Booking.BookingStatus.PAID).paymentStatus(Booking.PaymentStatus.PAID).build();
        Membership membership=Membership.builder().id(7L).membershipCode("M-A").tier(MembershipTier.builder().name("Gold").build()).points(1L).joinDate(LocalDate.now()).status(Membership.MembershipStatus.ACTIVE).build();
        Incident incident=Incident.builder().id(8L).zone(zone).description("safe").severity(Incident.IncidentSeverity.LOW).status(Incident.IncidentStatus.OPEN).build();
        Ticket ticket=Ticket.builder().id(9L).ticketCode("T-A").ticketType(type).validDate(LocalDate.now()).status(Ticket.TicketStatus.PAID).build();

        List<Object> values=List.of(OrderResponse.from(order), PaymentResourceResponse.from(payment),
                BookingResponse.from(booking), MembershipDto.Response.from(membership), IncidentDto.Response.from(incident),
                RideDto.from(ride), TicketResponse.from(ticket));
        for (Object value : values) {
            String json=mapper.writeValueAsString(value);
            assertThat(json).doesNotContain(FORBIDDEN).doesNotContain("hibernateLazyInitializer");
        }
    }
}
