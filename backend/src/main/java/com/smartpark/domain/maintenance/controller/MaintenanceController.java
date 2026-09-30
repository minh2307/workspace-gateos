package com.smartpark.domain.maintenance.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.maintenance.dto.MaintenanceDto;
import com.smartpark.domain.maintenance.service.MaintenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/maintenance")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','STAFF','EMPLOYEE')")
public class MaintenanceController {
    private final MaintenanceService service;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<MaintenanceDto.Response>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(service.findAll(pageable).map(MaintenanceDto.Response::from)));
    }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<MaintenanceDto.Response>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(MaintenanceDto.Response.from(service.findById(id))));
    }
    @PostMapping
    public ResponseEntity<ApiResponse<MaintenanceDto.Response>> create(@Valid @RequestBody MaintenanceDto.CreateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(MaintenanceDto.Response.from(service.create(request))));
    }
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<MaintenanceDto.Response>> update(@PathVariable Long id,
            @Valid @RequestBody MaintenanceDto.UpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(MaintenanceDto.Response.from(service.update(id, request))));
    }
}
