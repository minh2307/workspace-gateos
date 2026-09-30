package com.smartpark.domain.order.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.smartpark.domain.order.dto.CheckoutRequest;
import com.smartpark.domain.order.dto.CheckoutResponse;
import com.smartpark.domain.order.dto.OrderResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Page<OrderResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(orderService.findAll(pageable).map(OrderResponse::from)));
    }

    @GetMapping("/my-orders")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<java.util.List<OrderResponse>>> findMyOrders(@org.springframework.security.core.annotation.AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(orderService.findMyOrders(userDetails.getUsername()).stream().map(OrderResponse::from).toList()));
    }

    @PostMapping("/checkout")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<CheckoutResponse>> checkout(
            @Valid @RequestBody CheckoutRequest request,
            @RequestHeader("X-Idempotency-Key") String idempotencyKey,
            @org.springframework.security.core.annotation.AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails userDetails) {
        String username = userDetails != null ? userDetails.getUsername() : null;
        return ResponseEntity.ok(ApiResponse.success(orderService.checkout(request, username, idempotencyKey)));
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<OrderResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(OrderResponse.from(orderService.findById(id))));
    }

    @GetMapping("/code/{code}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<OrderResponse>> findByCode(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(OrderResponse.from(orderService.findByCode(code))));
    }

    @PostMapping("/code/{code}/confirm-payment")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<OrderResponse>> confirmPayment(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(OrderResponse.from(orderService.confirmPayment(code))));
    }

    @PostMapping("/code/{code}/cancel")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(OrderResponse.from(orderService.cancelOrder(code))));
    }
}
