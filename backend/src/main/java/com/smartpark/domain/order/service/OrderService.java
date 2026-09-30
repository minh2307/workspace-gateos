package com.smartpark.domain.order.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.customer.repository.CustomerRepository;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.OrderItem;
import com.smartpark.domain.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Lazy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.smartpark.domain.order.dto.CheckoutRequest;
import com.smartpark.domain.order.dto.CheckoutResponse;
import com.smartpark.domain.order.dto.PaymentDto;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import com.smartpark.security.CurrentUserService;

/**
 * OrderService - Xử lý đơn hàng (có thể link với booking hoặc mua trực tiếp).
 *
 * State machine:
 * PENDING ──(pay)─────────> PAID (sinh vé nếu mua vé)
 * PENDING ──(cancel)──────> CANCELLED
 * PAID    ──(refund)──────> REFUNDED
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final TicketTypeRepository ticketTypeRepository;

    @org.springframework.beans.factory.annotation.Autowired
    @Lazy
    private PaymentService paymentService;

    private final com.smartpark.domain.ticket.service.TicketService ticketService;
    private final com.smartpark.domain.ticket.repository.TicketRepository ticketRepository;
    private final com.smartpark.domain.auth.repository.UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final com.smartpark.domain.inventory.service.InventoryReservationService inventoryReservationService;
    private final com.smartpark.domain.order.repository.PaymentRepository paymentRepository;

    // ─────────────────────────────── QUERIES ───────────────────────────────

    @Transactional(readOnly = true)
    public Page<Order> findAll(Pageable pageable) {
        return orderRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Order findById(Long id) {
        if (currentUserService.isCustomer()) {
            return orderRepository.findByIdAndCustomerUserId(id, currentUserService.currentUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Order", id));
        }
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));
    }

    @Transactional(readOnly = true)
    public Order findByCode(String code) {
        if (currentUserService.isCustomer()) {
            return orderRepository.findByOrderCodeAndCustomerUserId(code, currentUserService.currentUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Order", code));
        }
        return orderRepository.findByOrderCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Order", code));
    }

    @Transactional(readOnly = true)
    public List<Order> findMyOrders(String username) {
        com.smartpark.domain.auth.entity.User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new ResourceNotFoundException("User", username));
        return orderRepository.findByCustomerUserId(user.getId());
    }

    // ─────────────────────────── CREATE ORDER ────────────────────────────

    @Transactional
    public Order createOrder(Long customerId, Long bookingId, List<OrderItem> items) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));

        BigDecimal subtotal = items.stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Giả lập logic tính thuế và giảm giá (sẽ tích hợp PromotionService sau)
        BigDecimal tax = subtotal.multiply(BigDecimal.valueOf(0.1)); // 10% tax
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal total = subtotal.add(tax).subtract(discount);

        String orderCode = "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        Order order = Order.builder()
                .customer(customer)
                .bookingId(bookingId)
                .orderCode(orderCode)
                .subtotal(subtotal)
                .taxAmount(tax)
                .discountAmount(discount)
                .totalAmount(total)
                .status(Order.OrderStatus.PENDING)
                .build();

        // Gắn order vào các item
        items.forEach(item -> item.setOrder(order));
        order.setItems(items);

        Order saved = orderRepository.save(order);
        log.info("[ORDER CREATED] code={} customerId={} total={}", orderCode, customerId, total);
        return saved;
    }

    // ────────────────────────── CHECKOUT FLOW ────────────────────────────

    @Transactional
    public CheckoutResponse checkout(CheckoutRequest request, String currentUsername) {
        return checkout(request, currentUsername, UUID.randomUUID().toString());
    }

    @Transactional
    public CheckoutResponse checkout(CheckoutRequest request, String currentUsername, String idempotencyKey) {
        if (!currentUserService.isCustomer()) {
            throw new org.springframework.security.access.AccessDeniedException("Only customers can checkout");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw new BusinessException("INVALID_IDEMPOTENCY_KEY", "X-Idempotency-Key không hợp lệ");
        }
        Customer customer = customerRepository.findById(currentUserService.currentCustomerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer", currentUserService.currentCustomerId()));
        Order existing = orderRepository.findByCustomerIdAndCheckoutIdempotencyKey(customer.getId(), idempotencyKey).orElse(null);
        if (existing != null) {
            PaymentDto.PaymentRequest retry = new PaymentDto.PaymentRequest();
            retry.setOrderCode(existing.getOrderCode());
            retry.setPaymentMethodCode(request.getPaymentMethod());
            PaymentDto.PaymentResponse retryPayment = paymentService.createPayment(retry);
            return checkoutResponse(existing, paymentRepository.findFirstByOrderId(existing.getId()).orElse(null), retryPayment.getPaymentUrl());
        }

        java.util.Set<Long> distinctTypes = new java.util.HashSet<>();
        for (CheckoutRequest.CheckoutItem item : request.getItems()) {
            if (item.getTicketTypeId() == null || !distinctTypes.add(item.getTicketTypeId())) {
                throw new BusinessException("DUPLICATE_TICKET_TYPE", "Mỗi loại vé chỉ được xuất hiện một lần");
            }
        }

        // 2. Tạo Order Items từ request
        List<OrderItem> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        for (CheckoutRequest.CheckoutItem reqItem : request.getItems()) {
            // Acquire the inventory row lock before reading price/stock. Reusing an
            // unlocked entity in the persistence context would defeat serialization.
            TicketType type = ticketTypeRepository.findByIdForUpdate(reqItem.getTicketTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("TicketType", reqItem.getTicketTypeId()));
            if (reqItem.getQuantity() <= 0 || reqItem.getQuantity() > 10) {
                throw new BusinessException("INVALID_TICKET_QUANTITY", "Số lượng vé phải từ 1 đến 10");
            }

            // Tạm thời lấy giá standardPrice
            BigDecimal unitPrice = type.getStandardPrice();
            BigDecimal itemTotal = unitPrice.multiply(BigDecimal.valueOf(reqItem.getQuantity()));
            subtotal = subtotal.add(itemTotal);

            OrderItem item = OrderItem.builder()
                    .itemType("TICKET")
                    .referenceId(type.getId())
                    .quantity(reqItem.getQuantity())
                    .unitPrice(unitPrice)
                    .totalPrice(itemTotal)
                    .build();
            items.add(item);
        }

        // 3. Tính tổng tiền và tạo Order
        BigDecimal tax = subtotal.multiply(BigDecimal.valueOf(0.1)); // Giả định thuế 10%
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal total = subtotal.add(tax).subtract(discount);

        String orderCode = "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        Order order = Order.builder()
                .customer(customer)
                .orderCode(orderCode)
                .subtotal(subtotal)
                .taxAmount(tax)
                .discountAmount(discount)
                .totalAmount(total)
                .status(Order.OrderStatus.PENDING_PAYMENT)
                .checkoutIdempotencyKey(idempotencyKey)
                .build();

        items.forEach(i -> i.setOrder(order));
        order.setItems(items);
        Order savedOrder = orderRepository.save(order);

        // 3.5. Reserve inventory only. Tickets are issued after a verified payment success.
        for (int i = 0; i < request.getItems().size(); i++) {
            CheckoutRequest.CheckoutItem reqItem = request.getItems().get(i);
            inventoryReservationService.reserve(savedOrder, reqItem.getTicketTypeId(), reqItem.getQuantity(), reqItem.getDate());
        }

        // 4. Tạo Payment URL thông qua PaymentService
        PaymentDto.PaymentRequest paymentRequest = new PaymentDto.PaymentRequest();
        paymentRequest.setOrderCode(orderCode);
        paymentRequest.setPaymentMethodCode(request.getPaymentMethod());

        PaymentDto.PaymentResponse paymentResponse = paymentService.createPayment(paymentRequest);

        log.info("[CHECKOUT COMPLETED] orderCode={} customerId={} paymentCreated={}",
                orderCode, customer.getId(), paymentResponse.getPaymentId() != null);

        return checkoutResponse(savedOrder, paymentRepository.findFirstByOrderId(savedOrder.getId()).orElse(null), paymentResponse.getPaymentUrl());
    }

    private CheckoutResponse checkoutResponse(Order order, com.smartpark.domain.order.entity.Payment payment, String paymentUrl) {
        return CheckoutResponse.builder().orderId(order.getId()).orderCode(order.getOrderCode())
                .payosOrderCode(payment == null ? null : payment.getPayosOrderCode())
                .paymentId(payment == null ? null : payment.getId())
                .paymentCode(payment == null ? null : payment.getPaymentCode())
                .paymentUrl(paymentUrl)
                .checkoutUrl(payment == null ? null : payment.getCheckoutUrl())
                .paymentLinkId(payment == null ? null : payment.getPaymentLinkId())
                .qrCode(payment == null ? null : payment.getQrCode())
                .orderStatus(order.getStatus()).paymentStatus(payment == null ? null : payment.getStatus())
                .reservationExpiresAt(inventoryReservationService.expirationForOrder(order.getId()))
                .expiresAt(payment == null ? null : payment.getExpiresAt())
                .currency(payment == null ? "VND" : payment.getCurrency())
                .description(payment == null ? null : payment.getPaymentDescription())
                .account(payment == null ? null : new PaymentDto.Account(payment.getRecipientBin(),
                        payment.getRecipientAccountNumber(), payment.getRecipientAccountName()))
                .subtotal(order.getSubtotal()).discount(order.getDiscountAmount()).total(order.getTotalAmount())
                .items(order.getItems().stream().map(i -> CheckoutResponse.Item.builder().ticketTypeId(i.getReferenceId())
                        .quantity(i.getQuantity()).unitPrice(i.getUnitPrice()).totalPrice(i.getTotalPrice()).build()).toList())
                .build();
    }

    // ────────────────────────── CONFIRM PAYMENT ────────────────────────────

    /**
     * Xác nhận thanh toán đơn hàng (sẽ gọi từ Payment Webhook).
     */
    @Transactional
    public Order confirmPayment(String orderCode) {
        Order order = findByCode(orderCode);

        if (order.getStatus() == Order.OrderStatus.PAID) return order;
        if (order.getStatus() != Order.OrderStatus.PENDING && order.getStatus() != Order.OrderStatus.PENDING_PAYMENT) {
            throw new ConflictException("ERR-ORD-001", "Chỉ có thể thanh toán đơn hàng PENDING.");
        }

        inventoryReservationService.confirmOrder(order.getId());
        Order saved = orderRepository.findByOrderCode(orderCode).orElseThrow();

        // TODO: Gọi MembershipService.addPoints(...) để tích điểm cho Customer

        log.info("[ORDER PAID] code={}", orderCode);
        return saved;
    }

    // ──────────────────────────── CANCEL ORDER ─────────────────────────────

    @Transactional
    public Order cancelOrder(String orderCode) {
        Order order = findByCode(orderCode);

        if (order.getStatus() == Order.OrderStatus.CANCELLED) {
            return order;
        }
        if (order.getStatus() == Order.OrderStatus.PAID) {
            throw new BusinessException("ERR-ORD-003", "Đơn hàng đã thanh toán. Vui lòng sử dụng luồng Hoàn tiền (Refund).");
        }

        inventoryReservationService.releaseOrder(order.getId(),
                com.smartpark.domain.inventory.entity.TicketInventoryReservation.ReservationStatus.CANCELLED,
                "Order cancelled before payment");
        Order saved = orderRepository.findByOrderCode(orderCode).orElseThrow();

        log.info("[ORDER CANCELLED] code={}", orderCode);
        return saved;
    }
}
