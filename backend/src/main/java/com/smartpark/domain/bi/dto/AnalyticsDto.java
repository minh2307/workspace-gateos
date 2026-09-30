package com.smartpark.domain.bi.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Stable DTO contracts for the Admin Analytics Dashboard.
 * All responses use projections — no JPA entities are ever exposed.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class AnalyticsDto {
    private AnalyticsDto() {}

    /* ─── Overview (KPI Cards) ─── */
    @Data @Builder
    public static class OverviewResponse {
        private BigDecimal todayRevenue;
        private BigDecimal monthRevenue;
        private BigDecimal totalRevenue;
        private long totalOrders;
        private long pendingOrders;
        private long successfulPayments;
        private long failedPayments;
        private long ticketsSold;
        private long ticketsCheckedIn;
        private long unusedTickets;
        private long unresolvedIncidents;
        private long activeMaintenance;
        private long totalCustomers;
        private long activeEmployees;
        private LocalDate periodFrom;
        private LocalDate periodTo;
    }

    /* ─── Revenue Trend ─── */
    @Data @Builder
    public static class RevenueTrendResponse {
        private List<RevenueTrendPoint> data;
        private BigDecimal grandTotal;
    }

    @Data @Builder
    public static class RevenueTrendPoint {
        private LocalDate date;
        private BigDecimal revenue;
        private long paymentCount;
        private long orderCount;
    }

    /* ─── Order Trend ─── */
    @Data @Builder
    public static class OrderTrendResponse {
        private List<OrderTrendPoint> data;
        private long grandTotal;
    }

    @Data @Builder
    public static class OrderTrendPoint {
        private LocalDate date;
        private long orderCount;
        private BigDecimal grossRevenue;
    }

    /* ─── Payment Status Distribution ─── */
    @Data @Builder
    public static class PaymentStatusResponse {
        private List<PaymentStatusItem> data;
        private long total;
    }

    @Data @Builder
    public static class PaymentStatusItem {
        private String status;
        private long count;
        private BigDecimal amount;
    }

    /* ─── Ticket Sales by Type ─── */
    @Data @Builder
    public static class TicketSalesResponse {
        private List<TicketSalesItem> data;
        private long totalSold;
        private BigDecimal totalRevenue;
    }

    @Data @Builder
    public static class TicketSalesItem {
        private String ticketTypeName;
        private long ticketsSold;
        private BigDecimal revenue;
    }

    @Data @Builder
    public static class TicketSalesTrendResponse {
        private List<TicketSalesTrendPoint> data;
        private long totalSold;
    }

    @Data @Builder
    public static class TicketSalesTrendPoint {
        private LocalDate date;
        private long ticketsSold;
        private BigDecimal revenue;
    }

    @Data @Builder
    public static class OrderStatusResponse {
        private List<OrderStatusItem> data;
        private long total;
    }

    @Data @Builder
    public static class OrderStatusItem {
        private String status;
        private long count;
        private BigDecimal amount;
    }

    @Data @Builder
    public static class ParkRevenueResponse {
        private List<ParkRevenueItem> data;
        private BigDecimal totalRevenue;
    }

    @Data @Builder
    public static class ParkRevenueItem {
        private String parkName;
        private BigDecimal revenue;
        private long paymentCount;
    }

    /* ─── Check-ins ─── */
    @Data @Builder
    public static class CheckInResponse {
        private List<CheckInByPark> byPark;
        private List<WeekdayVsWeekend> weekdayWeekend;
        private List<CheckInTrendPoint> trend;
        private long totalCheckIns;
    }

    @Data @Builder
    public static class CheckInByPark {
        private String parkName;
        private long checkIns;
    }

    @Data @Builder
    public static class WeekdayVsWeekend {
        private String label;
        private long count;
    }

    @Data @Builder
    public static class CheckInTrendPoint {
        private LocalDate date;
        private long checkIns;
    }

    /* ─── Incidents ─── */
    @Data @Builder
    public static class IncidentResponse {
        private List<IncidentBySeverity> data;
        private long total;
    }

    @Data @Builder
    public static class IncidentBySeverity {
        private String severity;
        private long count;
    }

    /* ─── Maintenance ─── */
    @Data @Builder
    public static class MaintenanceResponse {
        private List<MaintenanceByStatus> data;
        private long total;
    }

    @Data @Builder
    public static class MaintenanceByStatus {
        private String status;
        private long count;
        private BigDecimal estimatedCost;
    }

    /* ─── Filter params shared across endpoints ─── */
    @Data @Builder
    public static class AnalyticsFilter {
        private LocalDate from;
        private LocalDate to;
        private String parkId;
        private String zoneId;
        private String ticketTypeId;
    }
}
