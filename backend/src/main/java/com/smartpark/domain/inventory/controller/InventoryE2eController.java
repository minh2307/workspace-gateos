package com.smartpark.domain.inventory.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.inventory.service.InventoryExpirationScheduler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only trigger for deterministic HTTP races; this bean does not exist outside the e2e profile. */
@RestController
@Profile("e2e")
@RequestMapping("/api/v1/e2e/inventory")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class InventoryE2eController {
    private final InventoryExpirationScheduler scheduler;

    @PostMapping("/scan-expired")
    public ResponseEntity<ApiResponse<Void>> scanExpired() {
        scheduler.expireReservationsNow();
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
