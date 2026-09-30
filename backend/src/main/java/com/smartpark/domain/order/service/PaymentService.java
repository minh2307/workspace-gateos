package com.smartpark.domain.order.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.booking.service.BookingService;
import com.smartpark.domain.order.dto.PaymentDto;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.Payment;
import com.smartpark.domain.order.entity.PaymentMethod;
import com.smartpark.domain.order.entity.Refund;
import com.smartpark.domain.bi.entity.AnalyticsEvent;
import com.smartpark.domain.bi.service.AnalyticsEventPublisher;
import com.smartpark.domain.order.repository.PaymentMethodRepository;
import com.smartpark.domain.order.repository.PaymentRepository;
import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.domain.order.repository.RefundRepository;
import com.smartpark.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.util.*;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final OrderService orderService;
    private final BookingService bookingService;
    private final RefundRepository refundRepository;
    private final AnalyticsEventPublisher analyticsEventPublisher;
    private final CurrentUserService currentUserService;
    private final com.smartpark.domain.inventory.config.InventoryProperties inventoryProperties;
    private final com.smartpark.domain.inventory.service.InventoryReservationService inventoryReservationService;
    private final com.smartpark.domain.cart.service.CartService cartService;
    private final com.smartpark.event.outbox.PaymentEventFactory paymentEventFactory;
    private final PayOSGateway payOSGateway;

    @Transactional(readOnly = true)
    public Page<Payment> findAll(Pageable pageable) {
        return paymentRepository.findAll(pageable);
    }

    /**
     * Tạo giao dịch thanh toán và trả về URL payment gateway.
     */
    @Transactional
    public PaymentDto.PaymentResponse createPayment(PaymentDto.PaymentRequest request) {
        Order order = orderService.findByCode(request.getOrderCode());

        if (order.getStatus() != Order.OrderStatus.PENDING && order.getStatus() != Order.OrderStatus.PENDING_PAYMENT) {
            throw new ConflictException("ERR-PAY-001", "Chỉ có thể thanh toán đơn hàng PENDING.");
        }

        Optional<Payment> existing = paymentRepository.findFirstByOrderId(order.getId());
        if (existing.isPresent()) {
            if ("PAYOS".equalsIgnoreCase(existing.get().getProvider())) return response(existing.get());
            PaymentDto.PaymentResponse response = new PaymentDto.PaymentResponse();
            response.setPaymentUrl(createPaymentUrl(existing.get()));
            return response;
        }

        PaymentMethod method = paymentMethodRepository.findByCode(request.getPaymentMethodCode())
                .orElseThrow(() -> new ResourceNotFoundException("PaymentMethod", request.getPaymentMethodCode()));

        if (method.getStatus() != PaymentMethod.PaymentMethodStatus.ACTIVE) {
            throw new BusinessException("ERR-PAY-002", "Phương thức thanh toán này đang bảo trì.");
        }

        // Tạo record payment
        Payment payment = Payment.builder()
                .order(order)
                .paymentMethod(method)
                .amount(order.getTotalAmount())
                .status(Payment.PaymentStatus.PENDING)
                // Transaction Ref: kết hợp orderCode và timestamp để đảm bảo unique mỗi lần thử lại
                .transactionReference(order.getOrderCode() + "-" + System.currentTimeMillis())
                .expiresAt(LocalDateTime.now().plusMinutes(inventoryProperties.getReservationTtlMinutes()))
                .build();

        payment.setProvider(method.getCode().toUpperCase(Locale.ROOT));
        payment.setPaymentCode("PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT));
        paymentRepository.saveAndFlush(payment);

        if ("PAYOS".equalsIgnoreCase(method.getCode())) {
            long providerOrderCode = payment.getId();
            String description = "SP" + providerOrderCode;
            CreatePaymentLinkResponse link = payOSGateway.create(providerOrderCode,
                    order.getTotalAmount().longValueExact(), description,
                    payment.getExpiresAt().atZone(ZoneId.systemDefault()).toEpochSecond());
            validateCreatedLink(link, payment, description);
            payment.setPayosOrderCode(providerOrderCode);
            payment.setPaymentLinkId(link.getPaymentLinkId());
            payment.setCheckoutUrl(link.getCheckoutUrl());
            payment.setQrCode(link.getQrCode());
            payment.setPaymentDescription(link.getDescription());
            payment.setRecipientBin(link.getBin());
            payment.setRecipientAccountNumber(link.getAccountNumber());
            payment.setRecipientAccountName(link.getAccountName());
            if (link.getExpiredAt() != null) {
                payment.setExpiresAt(java.time.Instant.ofEpochSecond(link.getExpiredAt()).atZone(ZoneId.systemDefault()).toLocalDateTime());
            }
            paymentRepository.save(payment);
            return response(payment);
        }

        String paymentUrl = createPaymentUrl(payment);

        log.info("[PAYMENT CREATED] orderCode={} txRef={} method={}",
                order.getOrderCode(), payment.getTransactionReference(), method.getCode());

        PaymentDto.PaymentResponse response = new PaymentDto.PaymentResponse();
        response.setPaymentUrl(paymentUrl);
        return response;
    }

    private PaymentDto.PaymentResponse response(Payment payment) {
        PaymentDto.PaymentResponse response = new PaymentDto.PaymentResponse();
        response.setPaymentUrl(payment.getCheckoutUrl());
        response.setCheckoutUrl(payment.getCheckoutUrl());
        response.setPaymentId(payment.getId());
        response.setPaymentCode(payment.getPaymentCode());
        response.setOrderCode(payment.getPayosOrderCode());
        response.setPaymentLinkId(payment.getPaymentLinkId());
        response.setQrCode(payment.getQrCode());
        response.setStatus(payment.getStatus().name());
        response.setAmount(payment.getAmount());
        response.setCurrency(payment.getCurrency());
        response.setDescription(payment.getPaymentDescription());
        response.setExpiresAt(payment.getExpiresAt());
        response.setAccount(new PaymentDto.Account(payment.getRecipientBin(), payment.getRecipientAccountNumber(),
                payment.getRecipientAccountName()));
        return response;
    }

    private void validateCreatedLink(CreatePaymentLinkResponse link, Payment payment, String description) {
        if (link == null || link.getQrCode() == null || link.getQrCode().isBlank()
                || link.getPaymentLinkId() == null || link.getPaymentLinkId().isBlank()
                || link.getCheckoutUrl() == null || link.getCheckoutUrl().isBlank()) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "PAYOS_INVALID_CREATE_RESPONSE",
                    "PayOS did not return a complete payment request");
        }
        if (!Objects.equals(link.getOrderCode(), payment.getId())
                || !Objects.equals(link.getAmount(), payment.getAmount().longValueExact())
                || !"VND".equals(link.getCurrency()) || !description.equals(link.getDescription())) {
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "PAYOS_CREATE_REFERENCE_MISMATCH",
                    "PayOS payment request does not match the SmartPark order");
        }
    }

    private String createPaymentUrl(Payment payment) {
        if ("PAYOS".equalsIgnoreCase(payment.getPaymentMethod().getCode())) return payment.getCheckoutUrl();
        throw new BusinessException("ERR-PAY-003", "Phương thức thanh toán không được hỗ trợ để tạo URL.");
    }

    /** Only a verified PayOS webhook may perform this terminal transition. */
    @Transactional
    public void processPayOSWebhook(Webhook webhook) {
        final WebhookData data;
        try {
            data = payOSGateway.verify(webhook);
        } catch (RuntimeException invalid) {
            log.warn("[PAYOS WEBHOOK] invalid signature category={}", invalid.getClass().getSimpleName());
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "PAYOS_INVALID_SIGNATURE", "Invalid PayOS webhook signature");
        }
        if (data == null || data.getOrderCode() == null) {
            throw new BusinessException("PAYOS_INVALID_DATA", "PayOS webhook data is incomplete");
        }
        PaymentRepository.TransitionTarget target = paymentRepository.findTransitionTargetByPayosOrderCode(data.getOrderCode())
                .orElseThrow(() -> new ResourceNotFoundException("PayOS orderCode", data.getOrderCode()));
        Order order = orderRepository.findByIdForUpdate(target.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", target.getOrderId()));
        Payment payment = paymentRepository.findByIdForUpdate(target.getPaymentId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", target.getPaymentId()));

        if (!"PAYOS".equals(payment.getProvider()) || !Objects.equals(payment.getPayosOrderCode(), data.getOrderCode())
                || !Objects.equals(payment.getPaymentLinkId(), data.getPaymentLinkId())) {
            throw new BusinessException("PAYOS_REFERENCE_MISMATCH", "PayOS payment reference mismatch");
        }
        if (data.getAmount() == null || payment.getAmount().compareTo(BigDecimal.valueOf(data.getAmount())) != 0) {
            log.warn("[PAYOS WEBHOOK] amount mismatch paymentCode={}", payment.getPaymentCode());
            throw new BusinessException("PAYOS_AMOUNT_MISMATCH", "PayOS amount does not match order total");
        }
        if (!"VND".equals(data.getCurrency()) || !"00".equals(data.getCode())
                || webhook.getSuccess() == null || !webhook.getSuccess()) {
            throw new BusinessException("PAYOS_PAYMENT_NOT_SUCCESSFUL", "PayOS webhook is not a successful payment");
        }
        if (payment.getStatus() == Payment.PaymentStatus.SUCCESS) return;
        if (payment.getStatus() == Payment.PaymentStatus.EXPIRED || order.getStatus() == Order.OrderStatus.EXPIRED) {
            throw new ConflictException("RESERVATION_EXPIRED", "Reservation đã hết hạn; payment cần đối soát thủ công");
        }
        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new ConflictException("PAYMENT_NOT_CONFIRMABLE", "Payment is not confirmable");
        }

        var issuedTickets = inventoryReservationService.confirmOrder(order.getId());
        payment.setStatus(Payment.PaymentStatus.SUCCESS);
        payment.setPaymentTime(parsePayOSTime(data.getTransactionDateTime()));
        payment.setProviderTransactionId(data.getReference());
        paymentRepository.save(payment);
        cartService.clearAfterVerifiedPayment(order.getCustomer().getUserId(), order);
        paymentEventFactory.paymentSucceeded(payment, order, issuedTickets);
    }

    private LocalDateTime parsePayOSTime(String value) {
        if (value == null || value.isBlank()) return LocalDateTime.now();
        try { return LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")); }
        catch (RuntimeException ignored) { return LocalDateTime.now(); }
    }

    /** Test-profile helper: exercises the same post-verification transaction without a browser-side success shortcut. */
    @Transactional
    public Payment completeForE2e(Long paymentId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        Order order = orderRepository.findByIdForUpdate(payment.getOrder().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", payment.getOrder().getId()));
        if (payment.getStatus() == Payment.PaymentStatus.SUCCESS) return payment;
        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new ConflictException("PAYMENT_NOT_CONFIRMABLE", "Payment is not confirmable");
        }
        var issuedTickets = inventoryReservationService.confirmOrder(order.getId());
        payment.setStatus(Payment.PaymentStatus.SUCCESS);
        payment.setPaymentTime(LocalDateTime.now());
        payment.setProviderTransactionId("E2E-VERIFIED-" + paymentId);
        paymentRepository.save(payment);
        cartService.clearAfterVerifiedPayment(order.getCustomer().getUserId(), order);
        paymentEventFactory.paymentSucceeded(payment, order, issuedTickets);
        return payment;
    }

    // ──────────────────────────── REFUND LOGIC ─────────────────────────────

    @Transactional(readOnly = true)
    public Payment findById(Long paymentId) {
        if (currentUserService.isCustomer()) {
            return paymentRepository.findByIdAndCustomerUserId(paymentId, currentUserService.currentUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        }
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
    }

    @Transactional
    public Payment cancel(Long paymentId) {
        Payment visible = findById(paymentId);
        Order order = orderRepository.findByIdForUpdate(visible.getOrder().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", visible.getOrder().getId()));
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        if (payment.getStatus() == Payment.PaymentStatus.CANCELLED) return payment;
        if (payment.getStatus() == Payment.PaymentStatus.SUCCESS || order.getStatus() == Order.OrderStatus.PAID) {
            throw new ConflictException("PAYMENT_ALREADY_SUCCESS", "Thanh toán đã thành công và không thể hủy.");
        }
        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new ConflictException("PAYMENT_NOT_CANCELLABLE", "Thanh toán không còn ở trạng thái có thể hủy.");
        }
        if ("PAYOS".equals(payment.getProvider()) && payment.getPayosOrderCode() != null) {
            payOSGateway.cancel(payment.getPayosOrderCode(), "Customer cancelled before payment");
        }
        inventoryReservationService.releaseOrder(order.getId(),
                com.smartpark.domain.inventory.entity.TicketInventoryReservation.ReservationStatus.CANCELLED,
                "Payment cancelled by customer");
        return paymentRepository.findById(paymentId).orElse(payment);
    }

    @Transactional
    public Refund requestRefund(Long paymentId, String reason) {
        Payment payment;
        if (currentUserService.isCustomer()) {
            payment = paymentRepository.findByIdAndCustomerUserId(paymentId, currentUserService.currentUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        } else {
            payment = paymentRepository.findById(paymentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Payment", paymentId));
        }

        if (payment.getStatus() != Payment.PaymentStatus.SUCCESS) {
            throw new ConflictException("ERR-PAY-004", "Chỉ có thể hoàn tiền cho giao dịch SUCCESS.");
        }

        refundRepository.findFirstByPaymentIdAndStatusIn(paymentId,
                        List.of(Refund.RefundStatus.PENDING, Refund.RefundStatus.APPROVED, Refund.RefundStatus.COMPLETED))
                .ifPresent(existing -> { throw new ConflictException("ERR-PAY-006", "Yêu cầu hoàn tiền đã tồn tại."); });

        Refund refund = Refund.builder()
                .payment(payment)
                .amount(payment.getAmount()) // Mặc định hoàn toàn bộ
                .reason(reason)
                .status(Refund.RefundStatus.PENDING)
                .build();

        log.info("[REFUND REQUESTED] paymentId={} amount={} reason={}", paymentId, payment.getAmount(), reason);
        return refundRepository.save(refund);
    }

    @Transactional
    public Refund approveRefund(Long refundId) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund", refundId));

        if (refund.getStatus() == Refund.RefundStatus.COMPLETED) {
            return refund;
        }
        if (refund.getStatus() != Refund.RefundStatus.PENDING) {
            throw new ConflictException("ERR-PAY-005", "Chỉ có thể duyệt hoàn tiền ở trạng thái PENDING.");
        }

        Payment payment = refund.getPayment();
        payment.setStatus(Payment.PaymentStatus.REFUNDED);
        paymentRepository.save(payment);

        refund.setStatus(Refund.RefundStatus.APPROVED);
        Refund saved = refundRepository.save(refund);

        // TODO: Call the configured gateway API to process the actual refund.
        // Once Gateway replies success, update status to COMPLETED. 
        // For now, we simulate success.
        
        saved.setStatus(Refund.RefundStatus.COMPLETED);
        refundRepository.save(saved);

        // Có thể cần gọi bookingService/ticketService để cancel nếu chưa cancel
        if (payment.getOrder().getBookingId() != null) {
            bookingService.updateStatus(payment.getOrder().getBookingId(),
                    com.smartpark.domain.booking.entity.Booking.BookingStatus.CANCELLED);
        }

        // Trigger REFUND_ISSUED
        analyticsEventPublisher.publish(
                AnalyticsEvent.EventType.REFUND_ISSUED,
                payment.getOrder().getCustomer().getId(),
                "Refund",
                refund.getId(),
                refund.getAmount(),
                Map.of(
                        "paymentId", payment.getId(),
                        "bookingId", payment.getOrder().getBookingId() != null ? payment.getOrder().getBookingId() : "",
                        "reason", refund.getReason()
                )
        );

        log.info("[REFUND APPROVED] refundId={} paymentId={}", refundId, payment.getId());
        return saved;
    }
}
