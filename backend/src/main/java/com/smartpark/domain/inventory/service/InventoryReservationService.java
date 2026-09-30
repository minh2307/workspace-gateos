package com.smartpark.domain.inventory.service;

import com.smartpark.common.exception.ConflictException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.inventory.config.InventoryProperties;
import com.smartpark.domain.inventory.entity.TicketInventoryReservation;
import com.smartpark.domain.inventory.repository.TicketInventoryReservationRepository;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.OrderItem;
import com.smartpark.domain.order.entity.Payment;
import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.domain.order.repository.PaymentRepository;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketRepository;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InventoryReservationService {
    private final TicketInventoryReservationRepository reservationRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final TicketRepository ticketRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final InventoryProperties properties;

    @Transactional
    public TicketInventoryReservation reserve(Order order, Long ticketTypeId, int quantity, LocalDate visitDate) {
        return reservationRepository.findByOrderIdAndTicketTypeId(order.getId(), ticketTypeId)
                .orElseGet(() -> createReservation(order, ticketTypeId, quantity, visitDate));
    }

    private TicketInventoryReservation createReservation(Order order, Long ticketTypeId, int quantity, LocalDate visitDate) {
        if (quantity <= 0 || quantity > 10) {
            throw new ConflictException("INVALID_TICKET_QUANTITY", "Số lượng vé phải từ 1 đến 10");
        }
        TicketType type = ticketTypeRepository.findByIdForUpdate(ticketTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("TicketType", ticketTypeId));
        if (type.getStatus() != TicketType.TicketTypeStatus.ACTIVE) {
            throw new ConflictException("TICKET_TYPE_INACTIVE", "Loại vé hiện không mở bán");
        }
        if (type.getPark() == null || type.getPark().getStatus() != com.smartpark.domain.park.entity.Park.ParkStatus.ACTIVE) {
            throw new ConflictException("PARK_INACTIVE", "Công viên hiện không hoạt động");
        }
        LocalDate effectiveDate = visitDate == null ? LocalDate.now() : visitDate;
        if (effectiveDate.isBefore(LocalDate.now())) {
            throw new ConflictException("INVALID_VISIT_DATE", "Ngày sử dụng vé không hợp lệ");
        }
        if (type.getAvailableQuantity() < quantity) {
            throw new ConflictException("INSUFFICIENT_TICKET_STOCK", "Số lượng vé còn lại không đủ");
        }
        type.setAvailableQuantity(type.getAvailableQuantity() - quantity);
        type.setReservedQuantity(type.getReservedQuantity() + quantity);
        assertInventoryInvariant(type);
        ticketTypeRepository.save(type);

        return reservationRepository.save(TicketInventoryReservation.builder()
                .reservationCode("RSV-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase())
                .order(order).ticketType(type).quantity(quantity).visitDate(effectiveDate)
                .status(TicketInventoryReservation.ReservationStatus.RESERVED)
                .expiresAt(LocalDateTime.now().plusMinutes(properties.getReservationTtlMinutes())).build());
    }

    @Transactional
    public List<Ticket> confirmOrder(Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        // Global terminal-transition lock order: Order -> Payment -> Reservation -> TicketType.
        paymentRepository.findFirstByOrderIdForUpdate(orderId);
        List<TicketInventoryReservation> reservations = reservationRepository.findByOrderIdForUpdate(orderId);
        if (reservations.isEmpty()) throw new ConflictException("RESERVATION_NOT_FOUND", "Order không có reservation");
        if (reservations.stream().allMatch(r -> r.getStatus() == TicketInventoryReservation.ReservationStatus.CONFIRMED)) {
            return ticketRepository.findByOrderCode(order.getOrderCode());
        }
        LocalDateTime now = LocalDateTime.now();
        List<Ticket> issued = new ArrayList<>();
        for (TicketInventoryReservation reservation : reservations) {
            if (reservation.getStatus() != TicketInventoryReservation.ReservationStatus.RESERVED) {
                throw new ConflictException("INVALID_RESERVATION_STATE", "Reservation không còn ở trạng thái RESERVED");
            }
            if (!reservation.getExpiresAt().isAfter(now)) {
                throw new ConflictException("RESERVATION_EXPIRED", "Reservation đã hết hạn");
            }
            TicketType type = ticketTypeRepository.findByIdForUpdate(reservation.getTicketType().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("TicketType", reservation.getTicketType().getId()));
            type.setReservedQuantity(type.getReservedQuantity() - reservation.getQuantity());
            type.setSoldQuantity(type.getSoldQuantity() + reservation.getQuantity());
            assertInventoryInvariant(type);
            ticketTypeRepository.save(type);
            OrderItem item = order.getItems().stream()
                    .filter(i -> "TICKET".equals(i.getItemType()) && reservation.getTicketType().getId().equals(i.getReferenceId()))
                    .findFirst().orElseThrow(() -> new ConflictException("ORDER_ITEM_NOT_FOUND", "Không tìm thấy order item cho reservation"));
            long existing = ticketRepository.countByOrderItemId(item.getId());
            for (long i = existing; i < reservation.getQuantity(); i++) {
                issued.add(ticketRepository.save(Ticket.builder().orderItemId(item.getId()).customer(order.getCustomer())
                        .ticketType(type).ticketCode(UUID.randomUUID().toString().replace("-", "").toUpperCase())
                        .status(Ticket.TicketStatus.PAID).validDate(reservation.getVisitDate()).build()));
            }
            reservation.setStatus(TicketInventoryReservation.ReservationStatus.CONFIRMED);
            reservation.setConfirmedAt(now);
            reservationRepository.save(reservation);
        }
        order.setStatus(Order.OrderStatus.PAID);
        orderRepository.save(order);
        return issued;
    }

    @Transactional
    public boolean releaseOrder(Long orderId, TicketInventoryReservation.ReservationStatus target, String reason) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        // Acquire Payment before reservation/type locks, matching the IPN path.
        Payment payment = paymentRepository.findFirstByOrderIdForUpdate(orderId).orElse(null);
        boolean changed = false;
        for (TicketInventoryReservation reservation : reservationRepository.findByOrderIdForUpdate(orderId)) {
            changed |= releaseLocked(reservation, target, reason);
        }
        if (changed) {
            order.setStatus(target == TicketInventoryReservation.ReservationStatus.EXPIRED
                    ? Order.OrderStatus.EXPIRED : Order.OrderStatus.CANCELLED);
            if (payment != null) {
                if (payment.getStatus() == Payment.PaymentStatus.PENDING) {
                    payment.setStatus(target == TicketInventoryReservation.ReservationStatus.EXPIRED
                            ? Payment.PaymentStatus.EXPIRED : Payment.PaymentStatus.CANCELLED);
                    paymentRepository.save(payment);
                }
            }
        }
        return changed;
    }

    @Transactional
    public boolean expireOne(Long reservationId) {
        TicketInventoryReservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", reservationId));
        if (reservation.getStatus() != TicketInventoryReservation.ReservationStatus.RESERVED
                || reservation.getExpiresAt().isAfter(LocalDateTime.now())) return false;
        return releaseOrder(reservation.getOrder().getId(), TicketInventoryReservation.ReservationStatus.EXPIRED,
                "Reservation TTL elapsed");
    }

    private boolean releaseLocked(TicketInventoryReservation reservation,
                                  TicketInventoryReservation.ReservationStatus target, String reason) {
        if (reservation.getStatus() != TicketInventoryReservation.ReservationStatus.RESERVED) return false;
        if (target != TicketInventoryReservation.ReservationStatus.RELEASED
                && target != TicketInventoryReservation.ReservationStatus.EXPIRED
                && target != TicketInventoryReservation.ReservationStatus.CANCELLED) {
            throw new ConflictException("INVALID_RESERVATION_TRANSITION", "Trạng thái release không hợp lệ");
        }
        TicketType type = ticketTypeRepository.findByIdForUpdate(reservation.getTicketType().getId())
                .orElseThrow(() -> new ResourceNotFoundException("TicketType", reservation.getTicketType().getId()));
        type.setReservedQuantity(type.getReservedQuantity() - reservation.getQuantity());
        type.setAvailableQuantity(type.getAvailableQuantity() + reservation.getQuantity());
        assertInventoryInvariant(type);
        ticketTypeRepository.save(type);
        reservation.setStatus(target);
        reservation.setReleasedAt(LocalDateTime.now());
        reservation.setReleaseReason(reason);
        reservationRepository.save(reservation);
        return true;
    }

    private void assertInventoryInvariant(TicketType type) {
        int available = type.getAvailableQuantity();
        int reserved = type.getReservedQuantity();
        int sold = type.getSoldQuantity();
        if (available < 0 || reserved < 0 || sold < 0
                || available + reserved + sold != type.getTotalQuantity()) {
            throw new IllegalStateException("Ticket inventory invariant violated for ticketType=" + type.getId());
        }
    }

    @Transactional(readOnly = true)
    public LocalDateTime expirationForOrder(Long orderId) {
        return reservationRepository.findByOrderId(orderId).stream().map(TicketInventoryReservation::getExpiresAt)
                .min(LocalDateTime::compareTo).orElse(null);
    }
}
