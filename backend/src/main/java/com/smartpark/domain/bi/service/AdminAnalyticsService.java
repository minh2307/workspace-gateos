package com.smartpark.domain.bi.service;

import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.bi.dto.AnalyticsDto.*;
import com.smartpark.domain.employee.entity.Employee;
import com.smartpark.domain.employee.repository.EmployeeRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Read-only dashboard projections from the PostgreSQL analytics warehouse.
 * Operational customer/employee totals are read through the existing MySQL
 * repositories because those dimensions are not stored in the warehouse.
 */
@Service
public class AdminAnalyticsService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final NamedParameterJdbcTemplate analytics;
    private final UserRepository users;
    private final EmployeeRepository employees;

    public AdminAnalyticsService(@Qualifier("analyticsJdbcTemplate") JdbcTemplate analytics,
                                 UserRepository users,
                                 EmployeeRepository employees) {
        this.analytics = new NamedParameterJdbcTemplate(analytics);
        this.users = users;
        this.employees = employees;
    }

    private static int dateKey(LocalDate date) {
        return date.getYear() * 10_000 + date.getMonthValue() * 100 + date.getDayOfMonth();
    }

    private static AnalyticsFilter defaults(AnalyticsFilter input) {
        AnalyticsFilter filter = input == null ? AnalyticsFilter.builder().build() : input;
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (filter.getFrom() == null) filter.setFrom(today.minusDays(29));
        if (filter.getTo() == null) filter.setTo(today);
        if (filter.getFrom().isAfter(filter.getTo())) {
            LocalDate swap = filter.getFrom();
            filter.setFrom(filter.getTo());
            filter.setTo(swap);
        }
        return filter;
    }

    private static MapSqlParameterSource parameters(AnalyticsFilter filter) {
        return new MapSqlParameterSource()
                .addValue("fromKey", dateKey(filter.getFrom()))
                .addValue("toKey", dateKey(filter.getTo()))
                .addValue("parkId", filter.getParkId())
                .addValue("zoneId", filter.getZoneId())
                .addValue("ticketTypeId", filter.getTicketTypeId());
    }

    private static String parkFilter(String alias) {
        return " AND (CAST(:parkId AS VARCHAR) IS NULL OR " + alias + ".park_key = " +
                "(SELECT park_key FROM dim_park WHERE park_id = CAST(:parkId AS VARCHAR)))";
    }

    private static String zoneFilter(String alias) {
        return " AND (CAST(:zoneId AS VARCHAR) IS NULL OR " + alias + ".zone_key = " +
                "(SELECT zone_key FROM dim_zone WHERE zone_id = CAST(:zoneId AS VARCHAR)))";
    }

    private static String ticketTypeFilter(String alias) {
        return " AND (CAST(:ticketTypeId AS VARCHAR) IS NULL OR " + alias + ".ticket_type_key = " +
                "(SELECT ticket_type_key FROM dim_ticket_type WHERE ticket_type_id = CAST(:ticketTypeId AS VARCHAR)))";
    }

    private static String ticketFactFilters(String alias) {
        return parkFilter(alias) + zoneFilter(alias) + ticketTypeFilter(alias);
    }

    private static String orderFilters(String alias) {
        return parkFilter(alias) +
                " AND ((CAST(:zoneId AS VARCHAR) IS NULL AND CAST(:ticketTypeId AS VARCHAR) IS NULL) " +
                "OR EXISTS (SELECT 1 FROM fact_ticket_sales order_ticket WHERE order_ticket.order_id = " +
                alias + ".order_id" + zoneFilter("order_ticket") + ticketTypeFilter("order_ticket") + "))";
    }

    public OverviewResponse overview(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        params.addValue("todayKey", dateKey(today));
        params.addValue("monthStartKey", dateKey(today.withDayOfMonth(1)));

        String paymentFilters = orderFilters("p");
        String selectedRevenue = "SELECT COALESCE(SUM(p.amount),0) FROM fact_payments p " +
                "WHERE p.date_key BETWEEN :fromKey AND :toKey AND p.payment_status = 'SUCCESS'" + paymentFilters;
        String todayRevenue = "SELECT COALESCE(SUM(p.amount),0) FROM fact_payments p " +
                "WHERE p.date_key = :todayKey AND p.payment_status = 'SUCCESS'" + paymentFilters;
        String monthRevenue = "SELECT COALESCE(SUM(p.amount),0) FROM fact_payments p " +
                "WHERE p.date_key BETWEEN :monthStartKey AND :todayKey AND p.payment_status = 'SUCCESS'" + paymentFilters;

        long ticketsSold = queryLong("SELECT COALESCE(SUM(s.quantity),0) FROM fact_ticket_sales s " +
                "WHERE s.date_key BETWEEN :fromKey AND :toKey" + ticketFactFilters("s"), params);
        long checkedIn = queryLong("SELECT COALESCE(SUM(u.usage_count),0) FROM fact_ticket_usage u " +
                "WHERE u.date_key BETWEEN :fromKey AND :toKey" + ticketFactFilters("u"), params);

        return OverviewResponse.builder()
                .todayRevenue(queryDecimal(todayRevenue, params))
                .monthRevenue(queryDecimal(monthRevenue, params))
                .totalRevenue(queryDecimal(selectedRevenue, params))
                .totalOrders(queryLong("SELECT COUNT(*) FROM fact_orders o WHERE o.date_key BETWEEN :fromKey AND :toKey" + orderFilters("o"), params))
                .pendingOrders(queryLong("SELECT COUNT(*) FROM fact_orders o WHERE o.date_key BETWEEN :fromKey AND :toKey " +
                        "AND o.order_status IN ('PENDING','CREATED','PROCESSING')" + orderFilters("o"), params))
                .successfulPayments(queryLong("SELECT COUNT(*) FROM fact_payments p WHERE p.date_key BETWEEN :fromKey AND :toKey " +
                        "AND p.payment_status = 'SUCCESS'" + paymentFilters, params))
                .failedPayments(queryLong("SELECT COUNT(*) FROM fact_payments p WHERE p.date_key BETWEEN :fromKey AND :toKey " +
                        "AND p.payment_status IN ('FAILED','CANCELLED','EXPIRED')" + paymentFilters, params))
                .ticketsSold(ticketsSold)
                .ticketsCheckedIn(checkedIn)
                .unusedTickets(Math.max(0, ticketsSold - checkedIn))
                .unresolvedIncidents(queryLong("SELECT COALESCE(SUM(i.incident_count),0) FROM fact_incidents i " +
                        "WHERE i.date_key BETWEEN :fromKey AND :toKey AND i.status IN ('OPEN','INVESTIGATING')" +
                        parkFilter("i") + zoneFilter("i"), params))
                .activeMaintenance(queryLong("SELECT COALESCE(SUM(m.maintenance_count),0) FROM fact_maintenance m " +
                        "WHERE m.date_key BETWEEN :fromKey AND :toKey AND m.status IN ('CREATED','SCHEDULED','IN_PROGRESS','AWAITING_REVIEW')" +
                        parkFilter("m") + zoneFilter("m"), params))
                .totalCustomers(users.countCustomers())
                .activeEmployees(employees.countByStatus(Employee.EmployeeStatus.ACTIVE))
                .periodFrom(filter.getFrom())
                .periodTo(filter.getTo())
                .build();
    }

    public RevenueTrendResponse revenueTrend(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<RevenueTrendPoint> points = analytics.query(
                "SELECT d.calendar_date, COALESCE(SUM(CASE WHEN p.payment_status='SUCCESS' THEN p.amount ELSE 0 END),0) revenue, " +
                "COUNT(*) FILTER (WHERE p.payment_status='SUCCESS') payments, COUNT(DISTINCT p.order_id) FILTER (WHERE p.payment_status='SUCCESS') orders " +
                "FROM dim_date d LEFT JOIN fact_payments p ON p.date_key=d.date_key" + orderFilters("p") +
                " WHERE d.date_key BETWEEN :fromKey AND :toKey GROUP BY d.calendar_date ORDER BY d.calendar_date",
                params, (rs, row) -> RevenueTrendPoint.builder()
                        .date(rs.getDate("calendar_date").toLocalDate())
                        .revenue(rs.getBigDecimal("revenue"))
                        .paymentCount(rs.getLong("payments"))
                        .orderCount(rs.getLong("orders"))
                        .build());
        return RevenueTrendResponse.builder().data(points)
                .grandTotal(points.stream().map(RevenueTrendPoint::getRevenue).reduce(BigDecimal.ZERO, BigDecimal::add))
                .build();
    }

    public OrderTrendResponse orderTrend(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<OrderTrendPoint> points = analytics.query(
                "SELECT d.calendar_date, COUNT(o.fact_order_key) orders, COALESCE(SUM(o.net_amount),0) revenue " +
                "FROM dim_date d LEFT JOIN fact_orders o ON o.date_key=d.date_key" + orderFilters("o") +
                " WHERE d.date_key BETWEEN :fromKey AND :toKey GROUP BY d.calendar_date ORDER BY d.calendar_date",
                params, (rs, row) -> OrderTrendPoint.builder()
                        .date(rs.getDate("calendar_date").toLocalDate())
                        .orderCount(rs.getLong("orders"))
                        .grossRevenue(rs.getBigDecimal("revenue"))
                        .build());
        return OrderTrendResponse.builder().data(points)
                .grandTotal(points.stream().mapToLong(OrderTrendPoint::getOrderCount).sum()).build();
    }

    public PaymentStatusResponse paymentStatus(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<PaymentStatusItem> items = analytics.query(
                "SELECT p.payment_status, COUNT(*) cnt, COALESCE(SUM(p.amount),0) total_amount FROM fact_payments p " +
                "WHERE p.date_key BETWEEN :fromKey AND :toKey" + orderFilters("p") +
                " GROUP BY p.payment_status ORDER BY cnt DESC",
                params, (rs, row) -> PaymentStatusItem.builder().status(rs.getString("payment_status"))
                        .count(rs.getLong("cnt")).amount(rs.getBigDecimal("total_amount")).build());
        return PaymentStatusResponse.builder().data(items)
                .total(items.stream().mapToLong(PaymentStatusItem::getCount).sum()).build();
    }

    public OrderStatusResponse orderStatus(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<OrderStatusItem> items = analytics.query(
                "SELECT o.order_status, COUNT(*) cnt, COALESCE(SUM(o.net_amount),0) total_amount FROM fact_orders o " +
                "WHERE o.date_key BETWEEN :fromKey AND :toKey" + orderFilters("o") +
                " GROUP BY o.order_status ORDER BY cnt DESC",
                params, (rs, row) -> OrderStatusItem.builder().status(rs.getString("order_status"))
                        .count(rs.getLong("cnt")).amount(rs.getBigDecimal("total_amount")).build());
        return OrderStatusResponse.builder().data(items)
                .total(items.stream().mapToLong(OrderStatusItem::getCount).sum()).build();
    }

    public TicketSalesResponse ticketSales(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<TicketSalesItem> items = analytics.query(
                "SELECT tt.ticket_type_name, COALESCE(SUM(s.quantity),0) sold, COALESCE(SUM(s.gross_amount),0) rev " +
                "FROM fact_ticket_sales s JOIN dim_ticket_type tt ON s.ticket_type_key=tt.ticket_type_key " +
                "WHERE s.date_key BETWEEN :fromKey AND :toKey" + ticketFactFilters("s") +
                " GROUP BY tt.ticket_type_name ORDER BY sold DESC",
                params, (rs, row) -> TicketSalesItem.builder().ticketTypeName(rs.getString("ticket_type_name"))
                        .ticketsSold(rs.getLong("sold")).revenue(rs.getBigDecimal("rev")).build());
        return TicketSalesResponse.builder().data(items)
                .totalSold(items.stream().mapToLong(TicketSalesItem::getTicketsSold).sum())
                .totalRevenue(items.stream().map(TicketSalesItem::getRevenue).reduce(BigDecimal.ZERO, BigDecimal::add))
                .build();
    }

    public TicketSalesTrendResponse ticketSalesTrend(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<TicketSalesTrendPoint> points = analytics.query(
                "SELECT d.calendar_date, COALESCE(SUM(s.quantity),0) sold, COALESCE(SUM(s.gross_amount),0) revenue " +
                "FROM dim_date d LEFT JOIN fact_ticket_sales s ON s.date_key=d.date_key" + ticketFactFilters("s") +
                " WHERE d.date_key BETWEEN :fromKey AND :toKey GROUP BY d.calendar_date ORDER BY d.calendar_date",
                params, (rs, row) -> TicketSalesTrendPoint.builder().date(rs.getDate("calendar_date").toLocalDate())
                        .ticketsSold(rs.getLong("sold")).revenue(rs.getBigDecimal("revenue")).build());
        return TicketSalesTrendResponse.builder().data(points)
                .totalSold(points.stream().mapToLong(TicketSalesTrendPoint::getTicketsSold).sum()).build();
    }

    public ParkRevenueResponse parkRevenue(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<ParkRevenueItem> items = analytics.query(
                "SELECT park.park_name, COALESCE(SUM(p.amount),0) revenue, COUNT(*) payment_count " +
                "FROM fact_payments p JOIN dim_park park ON p.park_key=park.park_key " +
                "WHERE p.date_key BETWEEN :fromKey AND :toKey AND p.payment_status='SUCCESS'" + orderFilters("p") +
                " GROUP BY park.park_name ORDER BY revenue DESC",
                params, (rs, row) -> ParkRevenueItem.builder().parkName(rs.getString("park_name"))
                        .revenue(rs.getBigDecimal("revenue")).paymentCount(rs.getLong("payment_count")).build());
        return ParkRevenueResponse.builder().data(items)
                .totalRevenue(items.stream().map(ParkRevenueItem::getRevenue).reduce(BigDecimal.ZERO, BigDecimal::add))
                .build();
    }

    public CheckInResponse checkIns(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<CheckInByPark> byPark = analytics.query(
                "SELECT park.park_name, COALESCE(SUM(u.usage_count),0) check_ins FROM fact_ticket_usage u " +
                "JOIN dim_park park ON u.park_key=park.park_key WHERE u.date_key BETWEEN :fromKey AND :toKey" +
                ticketFactFilters("u") + " GROUP BY park.park_name ORDER BY check_ins DESC",
                params, (rs, row) -> CheckInByPark.builder().parkName(rs.getString("park_name"))
                        .checkIns(rs.getLong("check_ins")).build());
        List<WeekdayVsWeekend> weekdayWeekend = analytics.query(
                "SELECT CASE WHEN d.is_weekend THEN 'Cuối tuần' ELSE 'Ngày thường' END label, " +
                "COALESCE(SUM(u.usage_count),0) cnt FROM fact_ticket_usage u JOIN dim_date d ON u.date_key=d.date_key " +
                "WHERE u.date_key BETWEEN :fromKey AND :toKey" + ticketFactFilters("u") +
                " GROUP BY d.is_weekend ORDER BY d.is_weekend",
                params, (rs, row) -> WeekdayVsWeekend.builder().label(rs.getString("label")).count(rs.getLong("cnt")).build());
        List<CheckInTrendPoint> trend = analytics.query(
                "SELECT d.calendar_date, COALESCE(SUM(u.usage_count),0) check_ins FROM dim_date d " +
                "LEFT JOIN fact_ticket_usage u ON u.date_key=d.date_key" + ticketFactFilters("u") +
                " WHERE d.date_key BETWEEN :fromKey AND :toKey GROUP BY d.calendar_date ORDER BY d.calendar_date",
                params, (rs, row) -> CheckInTrendPoint.builder().date(rs.getDate("calendar_date").toLocalDate())
                        .checkIns(rs.getLong("check_ins")).build());
        return CheckInResponse.builder().byPark(byPark).weekdayWeekend(weekdayWeekend).trend(trend)
                .totalCheckIns(byPark.stream().mapToLong(CheckInByPark::getCheckIns).sum()).build();
    }

    public IncidentResponse incidents(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<IncidentBySeverity> items = analytics.query(
                "SELECT i.severity, COALESCE(SUM(i.incident_count),0) cnt FROM fact_incidents i " +
                "WHERE i.date_key BETWEEN :fromKey AND :toKey" + parkFilter("i") + zoneFilter("i") +
                " GROUP BY i.severity ORDER BY cnt DESC",
                params, (rs, row) -> IncidentBySeverity.builder().severity(rs.getString("severity")).count(rs.getLong("cnt")).build());
        return IncidentResponse.builder().data(items)
                .total(items.stream().mapToLong(IncidentBySeverity::getCount).sum()).build();
    }

    public MaintenanceResponse maintenance(AnalyticsFilter input) {
        AnalyticsFilter filter = defaults(input);
        MapSqlParameterSource params = parameters(filter);
        List<MaintenanceByStatus> items = analytics.query(
                "SELECT m.status, COALESCE(SUM(m.maintenance_count),0) cnt, COALESCE(SUM(m.estimated_cost),0) cost " +
                "FROM fact_maintenance m WHERE m.date_key BETWEEN :fromKey AND :toKey" + parkFilter("m") + zoneFilter("m") +
                " GROUP BY m.status ORDER BY cnt DESC",
                params, (rs, row) -> MaintenanceByStatus.builder().status(rs.getString("status"))
                        .count(rs.getLong("cnt")).estimatedCost(rs.getBigDecimal("cost")).build());
        return MaintenanceResponse.builder().data(items)
                .total(items.stream().mapToLong(MaintenanceByStatus::getCount).sum()).build();
    }

    private long queryLong(String sql, MapSqlParameterSource params) {
        Long result = analytics.queryForObject(sql, params, Long.class);
        return result == null ? 0L : result;
    }

    private BigDecimal queryDecimal(String sql, MapSqlParameterSource params) {
        BigDecimal result = analytics.queryForObject(sql, params, BigDecimal.class);
        return result == null ? BigDecimal.ZERO : result;
    }
}
