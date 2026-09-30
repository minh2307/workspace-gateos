package com.smartpark.domain.order.service;

import com.smartpark.common.exception.ConflictException;
import com.smartpark.domain.booking.service.BookingService;
import com.smartpark.domain.order.dto.PaymentDto;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.Payment;
import com.smartpark.domain.order.entity.PaymentMethod;
import com.smartpark.domain.order.entity.Refund;
import com.smartpark.domain.order.repository.PaymentMethodRepository;
import com.smartpark.domain.order.repository.PaymentRepository;
import com.smartpark.domain.order.repository.OrderRepository;
import com.smartpark.domain.order.repository.RefundRepository;
import com.smartpark.domain.bi.service.AnalyticsEventPublisher;
import com.smartpark.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private PaymentMethodRepository paymentMethodRepository;
    @Mock
    private OrderService orderService;
    @Mock
    private BookingService bookingService;
    @Mock
    private RefundRepository refundRepository;
    @Mock
    private AnalyticsEventPublisher analyticsEventPublisher;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private com.smartpark.domain.inventory.config.InventoryProperties inventoryProperties;
    @Mock
    private com.smartpark.domain.inventory.service.InventoryReservationService inventoryReservationService;
    @Mock
    private com.smartpark.domain.cart.service.CartService cartService;
    @Mock
    private com.smartpark.event.outbox.PaymentEventFactory paymentEventFactory;
    @Mock
    private PayOSGateway payOSGateway;

    @InjectMocks
    private PaymentService paymentService;

    private Order mockOrder;
    private PaymentMethod mockMethod;

    @BeforeEach
    void setup() {
        lenient().when(currentUserService.isCustomer()).thenReturn(false);
        lenient().when(inventoryProperties.getReservationTtlMinutes()).thenReturn(15L);
        lenient().when(inventoryReservationService.confirmOrder(anyLong())).thenReturn(java.util.List.of());
        mockOrder = Order.builder()
                .id(1L)
                .orderCode("ORD-123")
                .customer(com.smartpark.domain.customer.entity.Customer.builder()
                        .id(1L)
                        .userId(7L)
                        .build())
                .totalAmount(new BigDecimal("500000"))
                .status(Order.OrderStatus.PENDING)
                .build();

        mockMethod = PaymentMethod.builder()
                .code("PAYOS")
                .status(PaymentMethod.PaymentMethodStatus.ACTIVE)
                .build();
    }

    @Test
    void testCreatePayment_Success() {
        PaymentDto.PaymentRequest req = new PaymentDto.PaymentRequest();
        req.setOrderCode("ORD-123");
        req.setPaymentMethodCode("PAYOS");

        when(orderService.findByCode("ORD-123")).thenReturn(mockOrder);
        when(paymentMethodRepository.findByCode("PAYOS")).thenReturn(Optional.of(mockMethod));
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(9L);
            return payment;
        });
        CreatePaymentLinkResponse link = mock(CreatePaymentLinkResponse.class);
        when(link.getPaymentLinkId()).thenReturn("link-9");
        when(link.getCheckoutUrl()).thenReturn("https://pay.payos.vn/web/link-9");
        when(link.getQrCode()).thenReturn("qr-data");
        when(link.getOrderCode()).thenReturn(9L);
        when(link.getAmount()).thenReturn(500000L);
        when(link.getCurrency()).thenReturn("VND");
        when(link.getDescription()).thenReturn("SP9");
        when(payOSGateway.create(eq(9L), eq(500000L), anyString(), anyLong())).thenReturn(link);

        PaymentDto.PaymentResponse res = paymentService.createPayment(req);

        assertNotNull(res);
        assertEquals("https://pay.payos.vn/web/link-9", res.getPaymentUrl());
        verify(paymentRepository).saveAndFlush(any(Payment.class));
    }

    @Test
    void testCreatePayment_OrderNotPending() {
        mockOrder.setStatus(Order.OrderStatus.PAID);
        when(orderService.findByCode("ORD-123")).thenReturn(mockOrder);

        PaymentDto.PaymentRequest req = new PaymentDto.PaymentRequest();
        req.setOrderCode("ORD-123");

        assertThrows(ConflictException.class, () -> {
            paymentService.createPayment(req);
        });
    }

    @Test
    void testRequestRefund_InvalidRefund() {
        Payment mockPayment = Payment.builder()
                .id(1L)
                .status(Payment.PaymentStatus.PENDING) // Cannot refund a pending payment
                .amount(new BigDecimal("500000"))
                .build();

        when(paymentRepository.findById(1L)).thenReturn(Optional.of(mockPayment));

        assertThrows(ConflictException.class, () -> {
            paymentService.requestRefund(1L, "Customer requested");
        });
    }

    @Test
    void testApproveRefund_Success() {
        Payment mockPayment = Payment.builder()
                .id(1L)
                .amount(new BigDecimal("500000"))
                .status(Payment.PaymentStatus.SUCCESS)
                .order(mockOrder)
                .build();

        Refund mockRefund = Refund.builder()
                .id(1L)
                .payment(mockPayment)
                .amount(new BigDecimal("500000"))
                .status(Refund.RefundStatus.PENDING)
                .reason("Defective ticket")
                .build();

        when(refundRepository.findById(1L)).thenReturn(Optional.of(mockRefund));
        when(refundRepository.save(any(Refund.class))).thenAnswer(i -> i.getArgument(0));

        com.smartpark.domain.customer.entity.Customer mockCustomer = com.smartpark.domain.customer.entity.Customer.builder().id(1L).build();
        mockOrder.setCustomer(mockCustomer);
        mockOrder.setBookingId(10L);

        Refund approved = paymentService.approveRefund(1L);

        assertNotNull(approved);
        assertEquals(Refund.RefundStatus.COMPLETED, approved.getStatus());
        assertEquals(Payment.PaymentStatus.REFUNDED, mockPayment.getStatus());
        verify(bookingService).updateStatus(10L,
                com.smartpark.domain.booking.entity.Booking.BookingStatus.CANCELLED);
    }

    @Test
    void unsupportedMomoDoesNotReturnFakePaymentUrl() {
        PaymentDto.PaymentRequest req = new PaymentDto.PaymentRequest();
        req.setOrderCode("ORD-123");
        req.setPaymentMethodCode("MOMO");

        when(orderService.findByCode("ORD-123")).thenReturn(mockOrder);
        PaymentMethod momoMethod = PaymentMethod.builder().code("MOMO").status(PaymentMethod.PaymentMethodStatus.ACTIVE).build();
        when(paymentMethodRepository.findByCode("MOMO")).thenReturn(Optional.of(momoMethod));

        com.smartpark.common.exception.BusinessException error = assertThrows(
                com.smartpark.common.exception.BusinessException.class, () -> paymentService.createPayment(req));
        assertEquals("ERR-PAY-003", error.getErrorCode());
    }

    @Test
    void payOSCreateResponseMustContainMatchingReferencesAndQr() {
        PaymentDto.PaymentRequest req = new PaymentDto.PaymentRequest();
        req.setOrderCode("ORD-123"); req.setPaymentMethodCode("PAYOS");
        when(orderService.findByCode("ORD-123")).thenReturn(mockOrder);
        when(paymentMethodRepository.findByCode("PAYOS")).thenReturn(Optional.of(mockMethod));
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0); payment.setId(9L); return payment;
        });
        CreatePaymentLinkResponse invalid = mock(CreatePaymentLinkResponse.class);
        when(invalid.getOrderCode()).thenReturn(9L); when(invalid.getAmount()).thenReturn(1L);
        when(invalid.getPaymentLinkId()).thenReturn("link-9");
        when(invalid.getCheckoutUrl()).thenReturn("https://pay.payos.vn/web/link-9");
        when(invalid.getQrCode()).thenReturn("provider-qr");
        when(payOSGateway.create(eq(9L), eq(500000L), eq("SP9"), anyLong())).thenReturn(invalid);
        assertThrows(com.smartpark.common.exception.BusinessException.class, () -> paymentService.createPayment(req));
        verify(paymentRepository, never()).save(argThat(payment -> payment.getQrCode() != null));
    }

    @Test
    void customerCanCancelOwnedPendingPayOSPayment() {
        Payment payment = Payment.builder().id(9L).order(mockOrder).paymentMethod(mockMethod).provider("PAYOS")
                .payosOrderCode(9L).status(Payment.PaymentStatus.PENDING).build();
        when(currentUserService.isCustomer()).thenReturn(true);
        when(currentUserService.currentUserId()).thenReturn(7L);
        when(paymentRepository.findByIdAndCustomerUserId(9L, 7L)).thenReturn(Optional.of(payment));
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockOrder));
        when(paymentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(payment));
        when(paymentRepository.findById(9L)).thenReturn(Optional.of(payment));

        assertSame(payment, paymentService.cancel(9L));
        verify(payOSGateway).cancel(9L, "Customer cancelled before payment");
        verify(inventoryReservationService).releaseOrder(eq(1L),
                eq(com.smartpark.domain.inventory.entity.TicketInventoryReservation.ReservationStatus.CANCELLED), anyString());
    }

    @Test
    void validPayOSWebhookConfirmsAndEnqueuesExactlyOnce() {
        Payment payment = Payment.builder().id(9L).order(mockOrder).provider("PAYOS")
                .payosOrderCode(9L).paymentLinkId("link-9").amount(new BigDecimal("500000"))
                .status(Payment.PaymentStatus.PENDING).build();
        Webhook webhook = mock(Webhook.class);
        lenient().when(webhook.getSuccess()).thenReturn(true);
        WebhookData data = payOSData(500000L);
        when(payOSGateway.verify(webhook)).thenReturn(data);
        PaymentRepository.TransitionTarget target = mock(PaymentRepository.TransitionTarget.class);
        when(target.getOrderId()).thenReturn(1L); when(target.getPaymentId()).thenReturn(9L);
        when(paymentRepository.findTransitionTargetByPayosOrderCode(9L)).thenReturn(Optional.of(target));
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockOrder));
        when(paymentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(payment));

        paymentService.processPayOSWebhook(webhook);

        assertEquals(Payment.PaymentStatus.SUCCESS, payment.getStatus());
        verify(inventoryReservationService).confirmOrder(1L);
        verify(cartService).clearAfterVerifiedPayment(7L, mockOrder);
        verify(paymentEventFactory).paymentSucceeded(eq(payment),eq(mockOrder),anyList());
    }

    @Test
    void duplicatePayOSWebhookIsNoOp() {
        Payment payment = Payment.builder().id(9L).order(mockOrder).provider("PAYOS")
                .payosOrderCode(9L).paymentLinkId("link-9").amount(new BigDecimal("500000"))
                .status(Payment.PaymentStatus.SUCCESS).build();
        Webhook webhook = mock(Webhook.class);
        lenient().when(webhook.getSuccess()).thenReturn(true);
        WebhookData data = payOSData(500000L);
        when(payOSGateway.verify(webhook)).thenReturn(data);
        PaymentRepository.TransitionTarget target = mock(PaymentRepository.TransitionTarget.class);
        when(target.getOrderId()).thenReturn(1L); when(target.getPaymentId()).thenReturn(9L);
        when(paymentRepository.findTransitionTargetByPayosOrderCode(9L)).thenReturn(Optional.of(target));
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockOrder));
        when(paymentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(payment));
        paymentService.processPayOSWebhook(webhook);
        verifyNoInteractions(inventoryReservationService, cartService, paymentEventFactory);
    }

    @Test
    void payOSAmountMismatchDoesNotMutateBusinessState() {
        Payment payment = Payment.builder().id(9L).order(mockOrder).provider("PAYOS")
                .payosOrderCode(9L).paymentLinkId("link-9").amount(new BigDecimal("500000"))
                .status(Payment.PaymentStatus.PENDING).build();
        Webhook webhook = mock(Webhook.class);
        lenient().when(webhook.getSuccess()).thenReturn(true);
        WebhookData data = payOSData(1L);
        when(payOSGateway.verify(webhook)).thenReturn(data);
        PaymentRepository.TransitionTarget target = mock(PaymentRepository.TransitionTarget.class);
        when(target.getOrderId()).thenReturn(1L); when(target.getPaymentId()).thenReturn(9L);
        when(paymentRepository.findTransitionTargetByPayosOrderCode(9L)).thenReturn(Optional.of(target));
        when(orderRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockOrder));
        when(paymentRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(payment));
        assertThrows(com.smartpark.common.exception.BusinessException.class, () -> paymentService.processPayOSWebhook(webhook));
        assertEquals(Payment.PaymentStatus.PENDING, payment.getStatus());
        verifyNoInteractions(inventoryReservationService, paymentEventFactory);
    }

    @Test
    void invalidPayOSSignatureDoesNotLookUpPayment() {
        Webhook webhook = mock(Webhook.class);
        when(payOSGateway.verify(webhook)).thenThrow(new IllegalArgumentException("bad signature"));
        assertThrows(com.smartpark.common.exception.BusinessException.class, () -> paymentService.processPayOSWebhook(webhook));
        verify(paymentRepository, never()).findTransitionTargetByPayosOrderCode(any());
    }

    private WebhookData payOSData(long amount) {
        WebhookData data = mock(WebhookData.class);
        lenient().when(data.getOrderCode()).thenReturn(9L);
        lenient().when(data.getAmount()).thenReturn(amount);
        lenient().when(data.getCurrency()).thenReturn("VND");
        lenient().when(data.getPaymentLinkId()).thenReturn("link-9");
        lenient().when(data.getCode()).thenReturn("00");
        lenient().when(data.getReference()).thenReturn("bank-ref");
        return data;
    }
}
