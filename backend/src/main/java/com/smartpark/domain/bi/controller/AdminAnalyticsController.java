package com.smartpark.domain.bi.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.bi.dto.AnalyticsDto;
import com.smartpark.domain.bi.dto.AnalyticsDto.*;
import com.smartpark.domain.bi.service.AdminAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Secured ADMIN-only endpoints that expose aggregated analytics from the
 * PostgreSQL analytics warehouse. Never returns raw entities.
 */
@RestController
@RequestMapping("/api/v1/admin/analytics")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final AdminAnalyticsService analyticsService;

    private AnalyticsFilter buildFilter(LocalDate from, LocalDate to, String parkId, String zoneId, String ticketTypeId) {
        return AnalyticsFilter.builder()
                .from(from)
                .to(to)
                .parkId(parkId)
                .zoneId(zoneId)
                .ticketTypeId(ticketTypeId)
                .build();
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<OverviewResponse>> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.overview(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/revenue-trend")
    public ResponseEntity<ApiResponse<RevenueTrendResponse>> revenueTrend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.revenueTrend(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/order-trend")
    public ResponseEntity<ApiResponse<OrderTrendResponse>> orderTrend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.orderTrend(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/payment-status")
    public ResponseEntity<ApiResponse<PaymentStatusResponse>> paymentStatus(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.paymentStatus(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/ticket-sales")
    public ResponseEntity<ApiResponse<TicketSalesResponse>> ticketSales(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.ticketSales(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/ticket-sales-trend")
    public ResponseEntity<ApiResponse<TicketSalesTrendResponse>> ticketSalesTrend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.ticketSalesTrend(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/order-status")
    public ResponseEntity<ApiResponse<OrderStatusResponse>> orderStatus(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.orderStatus(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/park-revenue")
    public ResponseEntity<ApiResponse<ParkRevenueResponse>> parkRevenue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.parkRevenue(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/check-ins")
    public ResponseEntity<ApiResponse<CheckInResponse>> checkIns(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.checkIns(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/incidents")
    public ResponseEntity<ApiResponse<IncidentResponse>> incidents(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.incidents(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/maintenance")
    public ResponseEntity<ApiResponse<MaintenanceResponse>> maintenance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.maintenance(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }

    @GetMapping("/forecast")
    public ResponseEntity<ApiResponse<RevenueTrendResponse>> forecast(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String parkId,
            @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String ticketTypeId) {
        // Re-use revenue trend for now; full forecast integration uses the existing ForecastController
        return ResponseEntity.ok(ApiResponse.success(
                analyticsService.revenueTrend(buildFilter(from, to, parkId, zoneId, ticketTypeId))));
    }
}
