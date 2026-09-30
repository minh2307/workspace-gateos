package com.smartpark.domain.order.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.order.dto.PaymentResourceResponse;
import com.smartpark.domain.order.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/e2e/payments")
@Profile("e2e")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class PaymentE2eController {
    private final PaymentService service;
    @PostMapping("/{paymentId}/complete")
    public ApiResponse<PaymentResourceResponse> complete(@PathVariable Long paymentId) {
        return ApiResponse.success(PaymentResourceResponse.from(service.completeForE2e(paymentId)));
    }
}
