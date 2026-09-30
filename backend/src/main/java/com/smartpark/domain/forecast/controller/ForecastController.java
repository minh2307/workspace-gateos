package com.smartpark.domain.forecast.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.forecast.dto.ForecastDto.*;
import com.smartpark.domain.forecast.service.ForecastRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/forecasts")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ForecastController {
    private final ForecastRequestService service;

    @PostMapping
    public ResponseEntity<ApiResponse<Response>> create(@Valid @RequestBody CreateRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Forecast accepted", service.create(request)));
    }

    @GetMapping
    public ApiResponse<Page<Response>> list(@PageableDefault(size = 20, sort = "requestedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.success(service.list(pageable));
    }

    @GetMapping("/latest")
    public ApiResponse<Response> latest() { return ApiResponse.success(service.latest()); }

    @GetMapping("/summary")
    public ApiResponse<DashboardSummary> summary() { return ApiResponse.success(service.summary()); }

    @GetMapping("/{forecastCode}")
    public ApiResponse<Response> get(@PathVariable String forecastCode) { return ApiResponse.success(service.get(forecastCode)); }

    @PostMapping("/{forecastCode}/rerun")
    public ResponseEntity<ApiResponse<Response>> rerun(@PathVariable String forecastCode) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Forecast rerun accepted", service.rerun(forecastCode)));
    }
}
