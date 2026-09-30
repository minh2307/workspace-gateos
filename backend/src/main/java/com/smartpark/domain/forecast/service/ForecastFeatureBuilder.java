package com.smartpark.domain.forecast.service;

import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.forecast.exception.InsufficientDataException;
import com.smartpark.domain.forecast.exception.StaleAnalyticsDataException;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot.DailyFeature;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot.Summary;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.*;
import java.util.*;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ForecastFeatureBuilder {
    private final JdbcTemplate analytics;
    private final ForecastProperties properties;

    @Autowired
    public ForecastFeatureBuilder(@Qualifier("analyticsJdbcTemplate") JdbcTemplate analytics, ForecastProperties properties) {
        this.analytics = analytics; this.properties = properties;
    }
    /** Convenience constructor retained for isolated metric tests. */
    public ForecastFeatureBuilder(JdbcTemplate analytics) { this(analytics, new ForecastProperties()); }

    private static final String HISTORY_SQL = """
        SELECT d.calendar_date, d.is_weekend,
               COALESCE(m.visitor_count, pv.visitor_count, 0) visitors,
               COALESCE(m.gross_revenue, pr.gross_revenue, 0) revenue,
               COALESCE(m.tickets_sold, ts.tickets_sold, 0) tickets_sold,
               hp.peak_hour,
               COALESCE(m.incident_count, 0) incidents,
               COALESCE(m.maintenance_count, 0) maintenance
          FROM analytics.dim_date d
          LEFT JOIN analytics.fact_daily_metrics m ON m.date_key=d.date_key AND m.park_key=?
          LEFT JOIN analytics.park_visitors pv ON pv.date_key=d.date_key AND pv.park_key=?
          LEFT JOIN analytics.park_revenue pr ON pr.date_key=d.date_key AND pr.park_key=?
          LEFT JOIN (SELECT date_key, SUM(tickets_sold) tickets_sold
                       FROM analytics.ticket_sales_summary WHERE park_key=? GROUP BY date_key) ts ON ts.date_key=d.date_key
          LEFT JOIN LATERAL (SELECT hour_number peak_hour FROM analytics.hourly_visitors h
                              WHERE h.date_key=d.date_key ORDER BY visitor_count DESC, hour_number LIMIT 1) hp ON true
         WHERE d.calendar_date BETWEEN ? AND ?
         ORDER BY d.calendar_date
        """;

    public boolean parkExists(Long parkId) {
        Integer count = analytics.queryForObject(
                "SELECT COUNT(*) FROM analytics.dim_park WHERE park_key=? AND active=true", Integer.class, parkId);
        return count != null && count > 0;
    }

    public ForecastFeatureSnapshot build(Long parkId, ForecastType type, LocalDate forecastFrom,
                                         LocalDate forecastTo, int historyDays) {
        if (!parkExists(parkId)) throw new ResourceNotFoundException("Analytics park", parkId);
        /*
         * Warehouse ingestion is asynchronous.  A forecast requested after the latest
         * completed ETL day must still use the most recent contiguous observation window,
         * instead of silently querying only the future gap between the ETL watermark and
         * forecastFrom.  This is deliberately based on warehouse dates, never MySQL order
         * timestamps.
         */
        LocalDate latestObserved = latestObservedDate(parkId, forecastFrom.minusDays(1));
        if (latestObserved == null) {
            logQualification(parkId, type, 0, 0, 0, 0, 0, forecastFrom, null);
            throw new InsufficientDataException(0, requiredDays(type));
        }
        long warehouseLagDays = Math.max(0, Duration.between(latestObserved.atStartOfDay(),
                LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).atStartOfDay()).toDays());
        if (warehouseLagDays > properties.getMaxWarehouseLagDays()) {
            log.warn("forecast_warehouse_stale parkId={} dataThrough={} warehouseLagDays={} maxWarehouseLagDays={}",
                    parkId, latestObserved, warehouseLagDays, properties.getMaxWarehouseLagDays());
            throw new StaleAnalyticsDataException(latestObserved, warehouseLagDays);
        }
        LocalDate historyTo = latestObserved;
        LocalDate historyFrom = historyTo.minusDays(historyDays - 1L);
        List<DailyFeature> daily = analytics.query(HISTORY_SQL, (rs, row) -> {
            LocalDate date = rs.getDate("calendar_date").toLocalDate();
            Integer peak = (Integer) rs.getObject("peak_hour");
            return new DailyFeature(date, date.getDayOfWeek(), rs.getBoolean("is_weekend"),
                    rs.getLong("visitors"), rs.getBigDecimal("revenue"), rs.getLong("tickets_sold"),
                    peak, rs.getLong("incidents"), rs.getLong("maintenance"));
        }, parkId, parkId, parkId, parkId, Date.valueOf(historyFrom), Date.valueOf(historyTo));

        int rawDayCount = daily.size();
        int validStatusDayCount = (int) daily.stream().filter(this::hasCanonicalDailyMetric).count();
        int parkFilteredDayCount = (int) daily.stream().filter(this::hasAnyMetric).count();
        int completeMetricDayCount = (int) daily.stream().filter(d -> completeMetric(d, type)).count();
        int available = (int) daily.stream().filter(d -> qualifying(d, type)).count();
        logQualification(parkId, type, rawDayCount, validStatusDayCount, parkFilteredDayCount,
                completeMetricDayCount, available, forecastFrom, latestObserved);
        int required = requiredDays(type);
        if (available < required) throw new InsufficientDataException(available, required);
        return new ForecastFeatureSnapshot(parkId, type, historyFrom, historyTo, forecastFrom,
                forecastTo, List.copyOf(daily), summarize(daily, type), latestObserved, warehouseLagDays, available);
    }

    private LocalDate latestObservedDate(Long parkId, LocalDate upperBound) {
        return analytics.query("""
                SELECT MAX(calendar_date) FROM (
                    SELECT d.calendar_date FROM analytics.fact_daily_metrics m
                    JOIN analytics.dim_date d ON d.date_key=m.date_key WHERE m.park_key=?
                    UNION ALL SELECT d.calendar_date FROM analytics.park_visitors v
                    JOIN analytics.dim_date d ON d.date_key=v.date_key WHERE v.park_key=?
                    UNION ALL SELECT d.calendar_date FROM analytics.park_revenue r
                    JOIN analytics.dim_date d ON d.date_key=r.date_key WHERE r.park_key=?
                    UNION ALL SELECT d.calendar_date FROM analytics.ticket_sales_summary s
                    JOIN analytics.dim_date d ON d.date_key=s.date_key WHERE s.park_key=?
                ) observed WHERE calendar_date <= ?
                """, rs -> rs.next() && rs.getDate(1) != null ? rs.getDate(1).toLocalDate() : null,
                parkId, parkId, parkId, parkId, Date.valueOf(upperBound));
    }

    private int requiredDays(ForecastType type) { return type == ForecastType.PEAK_HOUR ? 7 : 14; }
    private boolean hasCanonicalDailyMetric(DailyFeature d) {
        return d.visitors() > 0 || d.revenue().signum() > 0 || d.ticketsSold() > 0 || d.incidents() > 0 || d.maintenance() > 0;
    }
    private boolean hasAnyMetric(DailyFeature d) { return hasCanonicalDailyMetric(d); }
    private boolean completeMetric(DailyFeature d, ForecastType type) {
        return switch (type) {
            case REVENUE_DAILY -> d.revenue().signum() > 0;
            case TICKET_DEMAND -> d.ticketsSold() > 0;
            case PEAK_HOUR -> d.peakHour() != null && d.visitors() > 0;
            case INCIDENT_RISK -> d.incidents() >= 0;
            case MAINTENANCE_DEMAND -> d.maintenance() >= 0;
            default -> d.visitors() > 0;
        };
    }
    private void logQualification(Long parkId, ForecastType type, int raw, int validStatus, int parkFiltered,
                                  int complete, int qualifying, LocalDate forecastFrom, LocalDate latestObserved) {
        log.info("forecast_history_qualification parkId={} type={} forecastFrom={} latestObservedDate={} rawDayCount={} validStatusDayCount={} parkFilteredDayCount={} completeMetricDayCount={} qualifyingDayCount={}",
                parkId, type, forecastFrom, latestObserved, raw, validStatus, parkFiltered, complete, qualifying);
    }

    private boolean qualifying(DailyFeature d, ForecastType type) {
        return switch (type) {
            case REVENUE_DAILY -> d.revenue().signum() > 0;
            case TICKET_DEMAND -> d.ticketsSold() > 0;
            case PEAK_HOUR -> d.peakHour() != null && d.visitors() > 0;
            case INCIDENT_RISK -> d.incidents() > 0;
            case MAINTENANCE_DEMAND -> d.maintenance() > 0;
            default -> d.visitors() > 0;
        };
    }

    Summary summarize(List<DailyFeature> daily, ForecastType type) {
        double avgVisitors = daily.stream().mapToLong(DailyFeature::visitors).average().orElse(0);
        double avgRevenue = daily.stream().map(DailyFeature::revenue).mapToDouble(BigDecimal::doubleValue).average().orElse(0);
        double avgTickets = daily.stream().mapToLong(DailyFeature::ticketsSold).average().orElse(0);
        double weekday = daily.stream().filter(d -> !d.weekend()).mapToLong(DailyFeature::visitors).average().orElse(0);
        double weekend = daily.stream().filter(DailyFeature::weekend).mapToLong(DailyFeature::visitors).average().orElse(0);
        ToDoubleFunction<DailyFeature> metric = metric(type);
        double rolling7 = daily.stream().skip(Math.max(0, daily.size() - 7)).mapToDouble(metric).average().orElse(0);
        int half = Math.max(1, daily.size() / 2);
        double first = daily.stream().limit(half).mapToDouble(metric).average().orElse(0);
        double second = daily.stream().skip(daily.size() - half).mapToDouble(metric).average().orElse(0);
        double trend = first == 0 ? 0 : ((second - first) / first) * 100;
        double mean = daily.stream().mapToDouble(metric).average().orElse(0);
        double variance = daily.stream().mapToDouble(d -> Math.pow(metric.applyAsDouble(d) - mean, 2)).average().orElse(0);
        double volatility = mean == 0 ? 0 : Math.sqrt(variance) / mean;
        Integer peak = daily.stream().filter(d -> d.peakHour() != null)
                .collect(Collectors.groupingBy(DailyFeature::peakHour, Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        Map<String, Double> seasonality = daily.stream().collect(Collectors.groupingBy(
                d -> d.dayOfWeek().name(), TreeMap::new, Collectors.averagingDouble(metric::applyAsDouble)));
        return new Summary(round(avgVisitors), round(avgRevenue), round(avgTickets), round(weekday),
                round(weekend), round(rolling7), round(trend), round(volatility), peak, seasonality);
    }

    private ToDoubleFunction<DailyFeature> metric(ForecastType type) {
        return switch (type) {
            case REVENUE_DAILY -> d -> d.revenue().doubleValue();
            case TICKET_DEMAND -> DailyFeature::ticketsSold;
            case INCIDENT_RISK -> DailyFeature::incidents;
            case MAINTENANCE_DEMAND -> DailyFeature::maintenance;
            default -> DailyFeature::visitors;
        };
    }

    private double round(double value) {
        return BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).doubleValue();
    }
}
