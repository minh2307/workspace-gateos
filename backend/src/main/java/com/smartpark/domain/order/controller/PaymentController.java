package com.smartpark.domain.order.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.order.dto.PaymentDto;
import com.smartpark.domain.order.entity.Refund;
import com.smartpark.domain.order.dto.PaymentResourceResponse;
import com.smartpark.domain.order.dto.RefundResponse;
import com.smartpark.domain.order.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import vn.payos.model.webhooks.Webhook;
import io.swagger.v3.oas.annotations.Operation;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<PaymentResourceResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.findAll(pageable).map(PaymentResourceResponse::from)));
    }

    @GetMapping("/{paymentId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PaymentResourceResponse>> findById(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success(PaymentResourceResponse.from(paymentService.findById(paymentId))));
    }

    @PostMapping("/{paymentId}/cancel")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PaymentResourceResponse>> cancel(@PathVariable Long paymentId) {
        return ResponseEntity.ok(ApiResponse.success(PaymentResourceResponse.from(paymentService.cancel(paymentId))));
    }

    /** Client calls this endpoint to create a PayOS payment link. */
    @PostMapping("/create")
    @Operation(summary = "Create a PayOS payment link")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<PaymentDto.PaymentResponse>> createPayment(
            @Valid @RequestBody PaymentDto.PaymentRequest request) {
        return ResponseEntity.ok(ApiResponse.success(paymentService.createPayment(request)));
    }

    @PostMapping("/payos-webhook")
    @Operation(summary = "Receive and verify a PayOS payment webhook", security = {})
    public ResponseEntity<Map<String, String>> payosWebhook(@RequestBody Webhook webhook) {
        paymentService.processPayOSWebhook(webhook);
        return ResponseEntity.ok(Map.of("code", "00", "desc", "success"));
    }

    /** Navigation only: it deliberately performs no payment mutation. */
    @GetMapping("/payos-return")
    @Operation(summary = "Handle PayOS browser return navigation", security = {})
    public ResponseEntity<Map<String, String>> payosReturn(@RequestParam(required = false) Long orderCode) {
        return ResponseEntity.ok(Map.of("status", "CHECK_PAYMENT_STATUS", "orderCode",
                orderCode == null ? "" : orderCode.toString()));
    }

    @PostMapping("/{paymentId}/refunds")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<RefundResponse>> requestRefund(
            @PathVariable Long paymentId,
            @RequestParam String reason) {
        return ResponseEntity.ok(ApiResponse.success(RefundResponse.from(paymentService.requestRefund(paymentId, reason))));
    }

    @PostMapping("/refunds/{refundId}/approve")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<RefundResponse>> approveRefund(@PathVariable Long refundId) {
        return ResponseEntity.ok(ApiResponse.success(RefundResponse.from(paymentService.approveRefund(refundId))));
    }
}
