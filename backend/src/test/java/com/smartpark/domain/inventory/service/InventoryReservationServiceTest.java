package com.smartpark.domain.inventory.service;

import com.smartpark.common.exception.ConflictException;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.inventory.config.InventoryProperties;
import com.smartpark.domain.inventory.entity.TicketInventoryReservation;
import com.smartpark.domain.inventory.repository.TicketInventoryReservationRepository;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.OrderItem;
import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.domain.order.repository.PaymentRepository;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketRepository;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryReservationServiceTest {
    @Mock TicketInventoryReservationRepository reservations;
    @Mock TicketTypeRepository types;
    @Mock TicketRepository tickets;
    @Mock OrderRepository orders;
    @Mock PaymentRepository payments;
    InventoryReservationService service;
    TicketType type;
    Order order;

    @BeforeEach
    void setUp() {
        InventoryProperties properties = new InventoryProperties();
        properties.setReservationTtlMinutes(15);
        service = new InventoryReservationService(reservations, types, tickets, orders, payments, properties);
        Park park = Park.builder().id(1L).status(Park.ParkStatus.ACTIVE).build();
        type = TicketType.builder().id(7L).park(park).name("Daily").standardPrice(BigDecimal.TEN)
                .totalQuantity(2).availableQuantity(2).reservedQuantity(0).soldQuantity(0)
                .status(TicketType.TicketTypeStatus.ACTIVE).build();
        OrderItem item = OrderItem.builder().id(9L).itemType("TICKET").referenceId(7L).quantity(1)
                .unitPrice(BigDecimal.TEN).totalPrice(BigDecimal.TEN).build();
        order = Order.builder().id(3L).orderCode("ORD-3").customer(Customer.builder().id(4L).build())
                .items(List.of(item)).status(Order.OrderStatus.PENDING_PAYMENT).build();
    }

    @Test void createReservationSuccess() {
        when(reservations.findByOrderIdAndTicketTypeId(3L, 7L)).thenReturn(Optional.empty());
        when(types.findByIdForUpdate(7L)).thenReturn(Optional.of(type));
        when(reservations.save(any())).thenAnswer(i -> i.getArgument(0));
        TicketInventoryReservation result = service.reserve(order, 7L, 1, LocalDate.now());
        assertThat(result.getStatus()).isEqualTo(TicketInventoryReservation.ReservationStatus.RESERVED);
        assertThat(type.getAvailableQuantity()).isEqualTo(1);
        assertThat(type.getReservedQuantity()).isEqualTo(1);
    }

    @Test void insufficientStockIsConflict() {
        type.setAvailableQuantity(0);
        when(reservations.findByOrderIdAndTicketTypeId(3L, 7L)).thenReturn(Optional.empty());
        when(types.findByIdForUpdate(7L)).thenReturn(Optional.of(type));
        assertThatThrownBy(() -> service.reserve(order, 7L, 1, LocalDate.now()))
                .isInstanceOf(ConflictException.class).hasMessageContaining("không đủ");
    }

    @Test void duplicateReserveReturnsExisting() {
        TicketInventoryReservation existing = reservation(TicketInventoryReservation.ReservationStatus.RESERVED);
        when(reservations.findByOrderIdAndTicketTypeId(3L, 7L)).thenReturn(Optional.of(existing));
        assertThat(service.reserve(order, 7L, 1, LocalDate.now())).isSameAs(existing);
        verifyNoInteractions(types);
    }

    @Test void confirmReservationAndIssueExactlyOnce() {
        TicketInventoryReservation reservation = reservation(TicketInventoryReservation.ReservationStatus.RESERVED);
        type.setAvailableQuantity(1); type.setReservedQuantity(1);
        when(orders.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdForUpdate(3L)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdForUpdate(3L)).thenReturn(List.of(reservation));
        when(types.findByIdForUpdate(7L)).thenReturn(Optional.of(type));
        when(tickets.countByOrderItemId(9L)).thenReturn(0L);
        when(tickets.save(any())).thenAnswer(i -> i.getArgument(0));
        service.confirmOrder(3L);
        assertThat(reservation.getStatus()).isEqualTo(TicketInventoryReservation.ReservationStatus.CONFIRMED);
        assertThat(type.getReservedQuantity()).isZero();
        assertThat(type.getSoldQuantity()).isEqualTo(1);
        verify(tickets, times(1)).save(any());
    }

    @Test void duplicateConfirmIsIdempotent() {
        TicketInventoryReservation reservation = reservation(TicketInventoryReservation.ReservationStatus.CONFIRMED);
        when(orders.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdForUpdate(3L)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdForUpdate(3L)).thenReturn(List.of(reservation));
        when(tickets.findByOrderCode("ORD-3")).thenReturn(List.of());
        service.confirmOrder(3L);
        verify(types, never()).save(any());
        verify(tickets, never()).save(any());
    }

    @Test void releaseRestoresStock() {
        TicketInventoryReservation reservation = reservation(TicketInventoryReservation.ReservationStatus.RESERVED);
        type.setAvailableQuantity(1); type.setReservedQuantity(1);
        when(orders.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdForUpdate(3L)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdForUpdate(3L)).thenReturn(List.of(reservation));
        when(types.findByIdForUpdate(7L)).thenReturn(Optional.of(type));
        assertThat(service.releaseOrder(3L, TicketInventoryReservation.ReservationStatus.CANCELLED, "test")).isTrue();
        assertThat(type.getAvailableQuantity()).isEqualTo(2);
        assertThat(type.getReservedQuantity()).isZero();
    }

    @Test void duplicateReleaseIsIdempotent() {
        TicketInventoryReservation reservation = reservation(TicketInventoryReservation.ReservationStatus.RELEASED);
        when(orders.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdForUpdate(3L)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdForUpdate(3L)).thenReturn(List.of(reservation));
        assertThat(service.releaseOrder(3L, TicketInventoryReservation.ReservationStatus.RELEASED, "again")).isFalse();
        verifyNoInteractions(types);
    }

    @Test void expiredReservationCannotConfirm() {
        TicketInventoryReservation reservation = reservation(TicketInventoryReservation.ReservationStatus.RESERVED);
        reservation.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(orders.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdForUpdate(3L)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdForUpdate(3L)).thenReturn(List.of(reservation));
        assertThatThrownBy(() -> service.confirmOrder(3L)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("hết hạn");
    }

    @Test void invalidReleaseTransitionIsRejected() {
        TicketInventoryReservation reservation = reservation(TicketInventoryReservation.ReservationStatus.RESERVED);
        when(orders.findByIdForUpdate(3L)).thenReturn(Optional.of(order));
        when(payments.findFirstByOrderIdForUpdate(3L)).thenReturn(Optional.empty());
        when(reservations.findByOrderIdForUpdate(3L)).thenReturn(List.of(reservation));
        assertThatThrownBy(() -> service.releaseOrder(3L, TicketInventoryReservation.ReservationStatus.CONFIRMED, "bad"))
                .isInstanceOf(ConflictException.class).hasMessageContaining("không hợp lệ");
    }

    private TicketInventoryReservation reservation(TicketInventoryReservation.ReservationStatus status) {
        return TicketInventoryReservation.builder().id(5L).reservationCode("RSV-5").order(order).ticketType(type)
                .quantity(1).visitDate(LocalDate.now()).expiresAt(LocalDateTime.now().plusMinutes(5)).status(status).build();
    }
}
