package com.smartpark.analytics.etl;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Repository
public class AnalyticsWarehouseRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public AnalyticsWarehouseRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    boolean claim(String eventId, String eventType, String topic, LocalDateTime occurredAt) {
        return jdbc.update("""
                INSERT INTO processed_analytics_event(event_id, event_type, topic, occurred_at)
                VALUES (:eventId, :eventType, :topic, :occurredAt)
                ON CONFLICT (event_id) DO NOTHING
                """, Map.of("eventId", eventId, "eventType", eventType, "topic", topic,
                "occurredAt", occurredAt)) == 1;
    }

    int ensureDate(LocalDate date) {
        int key = date.getYear() * 10_000 + date.getMonthValue() * 100 + date.getDayOfMonth();
        jdbc.update("""
                INSERT INTO dim_date(date_key, calendar_date, day_of_week, day_name, day_of_month,
                                     week_of_year, month_number, month_name, quarter_number, year_number, is_weekend)
                VALUES (:key, :date, EXTRACT(ISODOW FROM CAST(:date AS date)), TO_CHAR(CAST(:date AS date), 'FMDay'),
                        EXTRACT(DAY FROM CAST(:date AS date)), EXTRACT(WEEK FROM CAST(:date AS date)),
                        EXTRACT(MONTH FROM CAST(:date AS date)), TO_CHAR(CAST(:date AS date), 'FMMonth'),
                        EXTRACT(QUARTER FROM CAST(:date AS date)), EXTRACT(YEAR FROM CAST(:date AS date)),
                        EXTRACT(ISODOW FROM CAST(:date AS date)) IN (6, 7))
                ON CONFLICT (date_key) DO NOTHING
                """, Map.of("key", key, "date", date));
        return key;
    }

    int ensureTime(LocalDateTime timestamp) {
        int key = timestamp.getHour() * 100 + timestamp.getMinute();
        jdbc.update("""
                INSERT INTO dim_time(time_key, time_value, hour_number, minute_number, day_part)
                VALUES (:key, CAST(:time AS time), :hour, :minute,
                        CASE WHEN :hour < 6 THEN 'NIGHT' WHEN :hour < 12 THEN 'MORNING'
                             WHEN :hour < 18 THEN 'AFTERNOON' ELSE 'EVENING' END)
                ON CONFLICT (time_key) DO NOTHING
                """, Map.of("key", key, "time", timestamp.toLocalTime().withSecond(0).withNano(0),
                "hour", timestamp.getHour(), "minute", timestamp.getMinute()));
        return key;
    }

    long park(JsonNode payload) {
        return dimension("dim_park", "park_key", "park_id", "park_name",
                EventValue.text(payload, "UNKNOWN", "parkId"),
                EventValue.text(payload, "Unknown Park", "parkName"));
    }

    long zone(JsonNode payload, long parkKey) {
        String id = EventValue.text(payload, "UNKNOWN", "zoneId", "zoneCode");
        if ("UNKNOWN".equals(id)) return 0L;
        jdbc.update("""
                INSERT INTO dim_zone(zone_id, zone_name, park_key) VALUES (:id, :name, :parkKey)
                ON CONFLICT (zone_id) DO UPDATE SET zone_name = EXCLUDED.zone_name, park_key = EXCLUDED.park_key
                """, Map.of("id", id, "name", EventValue.text(payload, "Unknown Zone", "zoneName", "zone"),
                "parkKey", parkKey));
        return key("SELECT zone_key FROM dim_zone WHERE zone_id=:id", id);
    }

    long ticketType(JsonNode payload) {
        return dimension("dim_ticket_type", "ticket_type_key", "ticket_type_id", "ticket_type_name",
                EventValue.text(payload, "UNKNOWN", "ticketTypeId", "ticketTypeCode"),
                EventValue.text(payload, "Unknown Ticket", "ticketTypeName", "ticketType"));
    }

    long customerSegment(JsonNode payload) {
        return dimension("dim_customer_segment", "customer_segment_key", "segment_code", "segment_name",
                EventValue.text(payload, "UNKNOWN", "customerSegmentCode", "customerSegment"),
                EventValue.text(payload, "Unknown Segment", "customerSegmentName", "customerSegment"));
    }

    long paymentMethod(JsonNode payload) {
        return dimension("dim_payment_method", "payment_method_key", "method_code", "method_name",
                EventValue.text(payload, "UNKNOWN", "paymentMethodCode", "paymentMethod"),
                EventValue.text(payload, "Unknown Method", "paymentMethodName", "paymentMethod"));
    }

    long attraction(JsonNode payload, long parkKey, long zoneKey) {
        String id = EventValue.text(payload, "UNKNOWN", "attractionId", "rideId");
        if ("UNKNOWN".equals(id)) return 0L;
        jdbc.update("""
                INSERT INTO dim_attraction(attraction_id, attraction_name, attraction_type, park_key, zone_key)
                VALUES (:id, :name, :type, :parkKey, :zoneKey)
                ON CONFLICT (attraction_id) DO UPDATE SET attraction_name=EXCLUDED.attraction_name,
                    attraction_type=EXCLUDED.attraction_type, park_key=EXCLUDED.park_key, zone_key=EXCLUDED.zone_key
                """, Map.of("id", id,
                "name", EventValue.text(payload, "Unknown Attraction", "attractionName", "rideName"),
                "type", EventValue.text(payload, "UNKNOWN", "attractionType", "rideType"),
                "parkKey", parkKey, "zoneKey", zoneKey));
        return key("SELECT attraction_key FROM dim_attraction WHERE attraction_id=:id", id);
    }

    int insertPayment(String eventId, JsonNode p, int dateKey, int timeKey, long parkKey,
                      long segmentKey, long paymentMethodKey, LocalDateTime occurredAt) {
        var params = base(eventId, dateKey, timeKey, parkKey, occurredAt)
                .addValue("paymentId", EventValue.text(p, eventId, "paymentId"))
                .addValue("paymentCode", EventValue.text(p, null, "paymentCode"))
                .addValue("orderId", EventValue.text(p, null, "orderId"))
                .addValue("customerId", EventValue.nullableLong(p, "customerId"))
                .addValue("segmentKey", segmentKey).addValue("paymentMethodKey", paymentMethodKey)
                .addValue("amount", EventValue.decimal(p, "amount"))
                .addValue("currency", EventValue.text(p, "VND", "currency"));
        int facts = jdbc.update("""
                INSERT INTO fact_payments(event_id,payment_id,payment_code,order_id,customer_id,date_key,time_key,
                    park_key,customer_segment_key,payment_method_key,amount,currency,payment_status,occurred_at)
                VALUES (:eventId,:paymentId,:paymentCode,:orderId,:customerId,:dateKey,:timeKey,:parkKey,
                    :segmentKey,:paymentMethodKey,:amount,:currency,'SUCCESS',:occurredAt)
                """, params);
        facts += jdbc.update("""
                INSERT INTO fact_orders(event_id,order_id,order_code,customer_id,date_key,time_key,park_key,
                    customer_segment_key,order_status,gross_amount,discount_amount,net_amount,currency,occurred_at)
                VALUES (:eventId,:orderId,:orderCode,:customerId,:dateKey,:timeKey,:parkKey,:segmentKey,'PAID',
                    :amount,0,:amount,:currency,:occurredAt)
                """, params.addValue("orderCode", EventValue.text(p, null, "orderCode")));
        upsertPaymentAggregates(dateKey, parkKey, EventValue.decimal(p, "amount"));
        return facts;
    }

    int insertTicketSale(String eventId, JsonNode p, int dateKey, int timeKey, long parkKey,
                         long zoneKey, long ticketTypeKey, long segmentKey, LocalDateTime occurredAt) {
        BigDecimal unitPrice = EventValue.decimal(p, "unitPrice", "amount", "price");
        int quantity = Math.max(1, p.path("quantity").asInt(1));
        var params = base(eventId, dateKey, timeKey, parkKey, occurredAt)
                .addValue("ticketId", EventValue.text(p, eventId, "ticketId"))
                .addValue("ticketCode", EventValue.text(p, null, "ticketCode"))
                .addValue("orderId", EventValue.text(p, null, "orderId", "orderCode"))
                .addValue("customerId", EventValue.nullableLong(p, "customerId"))
                .addValue("zoneKey", zoneKey).addValue("ticketTypeKey", ticketTypeKey)
                .addValue("segmentKey", segmentKey).addValue("quantity", quantity)
                .addValue("unitPrice", unitPrice).addValue("grossAmount", unitPrice.multiply(BigDecimal.valueOf(quantity)));
        int facts = jdbc.update("""
                INSERT INTO fact_ticket_sales(event_id,ticket_id,ticket_code,order_id,customer_id,date_key,time_key,
                    park_key,zone_key,ticket_type_key,customer_segment_key,quantity,unit_price,gross_amount,occurred_at)
                VALUES (:eventId,:ticketId,:ticketCode,:orderId,:customerId,:dateKey,:timeKey,:parkKey,:zoneKey,
                    :ticketTypeKey,:segmentKey,:quantity,:unitPrice,:grossAmount,:occurredAt)
                """, params);
        upsertTicketAggregates(dateKey, parkKey, ticketTypeKey, quantity,
                unitPrice.multiply(BigDecimal.valueOf(quantity)));
        return facts;
    }

    int insertTicketUsage(String eventId, JsonNode p, int dateKey, int timeKey, long parkKey,
                          long zoneKey, long ticketTypeKey, long segmentKey, long attractionKey,
                          LocalDateTime occurredAt) {
        var params = base(eventId, dateKey, timeKey, parkKey, occurredAt)
                .addValue("ticketId", EventValue.text(p, eventId, "ticketId"))
                .addValue("ticketCode", EventValue.text(p, null, "ticketCode"))
                .addValue("customerId", EventValue.nullableLong(p, "customerId"))
                .addValue("zoneKey", zoneKey).addValue("ticketTypeKey", ticketTypeKey)
                .addValue("segmentKey", segmentKey).addValue("attractionKey", attractionKey);
        int facts = jdbc.update("""
                INSERT INTO fact_ticket_usage(event_id,ticket_id,ticket_code,customer_id,date_key,time_key,park_key,
                    zone_key,ticket_type_key,customer_segment_key,attraction_key,usage_count,occurred_at)
                VALUES (:eventId,:ticketId,:ticketCode,:customerId,:dateKey,:timeKey,:parkKey,:zoneKey,
                    :ticketTypeKey,:segmentKey,:attractionKey,1,:occurredAt)
                """, params);
        upsertVisitorAggregates(dateKey, timeKey / 100, parkKey);
        return facts;
    }

    int insertIncident(String eventId, JsonNode p, int dateKey, int timeKey, long parkKey,
                       long zoneKey, long attractionKey, LocalDateTime occurredAt) {
        var params = base(eventId, dateKey, timeKey, parkKey, occurredAt)
                .addValue("incidentId", EventValue.text(p, eventId, "incidentId"))
                .addValue("zoneKey", zoneKey).addValue("attractionKey", attractionKey)
                .addValue("type", EventValue.text(p, "UNKNOWN", "incidentType", "type"))
                .addValue("severity", EventValue.text(p, "UNKNOWN", "severity"))
                .addValue("status", EventValue.text(p, "OPEN", "status"));
        int facts = jdbc.update("""
                INSERT INTO fact_incidents(event_id,incident_id,date_key,time_key,park_key,zone_key,attraction_key,
                    incident_type,severity,status,incident_count,occurred_at)
                VALUES (:eventId,:incidentId,:dateKey,:timeKey,:parkKey,:zoneKey,:attractionKey,
                    :type,:severity,:status,1,:occurredAt)
                """, params);
        upsertDailyMetrics(dateKey, parkKey, 0, BigDecimal.ZERO, 0, 0, 1, 0, 0);
        return facts;
    }

    int insertMaintenance(String eventId, JsonNode p, int dateKey, int timeKey, long parkKey,
                          long zoneKey, long attractionKey, LocalDateTime occurredAt) {
        var params = base(eventId, dateKey, timeKey, parkKey, occurredAt)
                .addValue("maintenanceId", EventValue.text(p, eventId, "maintenanceId"))
                .addValue("zoneKey", zoneKey).addValue("attractionKey", attractionKey)
                .addValue("type", EventValue.text(p, "UNKNOWN", "maintenanceType", "type"))
                .addValue("priority", EventValue.text(p, "UNKNOWN", "priority"))
                .addValue("status", EventValue.text(p, "CREATED", "status"))
                .addValue("estimatedCost", EventValue.decimal(p, "estimatedCost"));
        int facts = jdbc.update("""
                INSERT INTO fact_maintenance(event_id,maintenance_id,date_key,time_key,park_key,zone_key,attraction_key,
                    maintenance_type,priority,status,estimated_cost,maintenance_count,occurred_at)
                VALUES (:eventId,:maintenanceId,:dateKey,:timeKey,:parkKey,:zoneKey,:attractionKey,
                    :type,:priority,:status,:estimatedCost,1,:occurredAt)
                """, params);
        upsertDailyMetrics(dateKey, parkKey, 0, BigDecimal.ZERO, 0, 0, 0, 1, 0);
        return facts;
    }

    private void upsertPaymentAggregates(int dateKey, long parkKey, BigDecimal amount) {
        jdbc.update("""
                INSERT INTO daily_revenue(date_key,gross_revenue,payment_count,order_count)
                VALUES (:dateKey,:amount,1,1)
                ON CONFLICT (date_key) DO UPDATE SET gross_revenue=daily_revenue.gross_revenue+EXCLUDED.gross_revenue,
                    payment_count=daily_revenue.payment_count+1, order_count=daily_revenue.order_count+1,
                    updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey, "amount", amount));
        jdbc.update("""
                INSERT INTO park_revenue(date_key,park_key,gross_revenue,payment_count)
                VALUES (:dateKey,:parkKey,:amount,1)
                ON CONFLICT (date_key,park_key) DO UPDATE SET gross_revenue=park_revenue.gross_revenue+EXCLUDED.gross_revenue,
                    payment_count=park_revenue.payment_count+1, updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey, "parkKey", parkKey, "amount", amount));
        upsertDailyMetrics(dateKey, parkKey, 1, amount, 0, 0, 0, 0, 0);
    }

    private void upsertTicketAggregates(int dateKey, long parkKey, long ticketTypeKey,
                                        int quantity, BigDecimal revenue) {
        jdbc.update("""
                INSERT INTO ticket_sales_summary(date_key,park_key,ticket_type_key,tickets_sold,gross_revenue)
                VALUES (:dateKey,:parkKey,:ticketTypeKey,:quantity,:revenue)
                ON CONFLICT (date_key,park_key,ticket_type_key) DO UPDATE
                    SET tickets_sold=ticket_sales_summary.tickets_sold+EXCLUDED.tickets_sold,
                        gross_revenue=ticket_sales_summary.gross_revenue+EXCLUDED.gross_revenue,
                        updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey, "parkKey", parkKey, "ticketTypeKey", ticketTypeKey,
                "quantity", quantity, "revenue", revenue));
        upsertDailyMetrics(dateKey, parkKey, 0, BigDecimal.ZERO, quantity, 0, 0, 0, 0);
    }

    private void upsertVisitorAggregates(int dateKey, int hour, long parkKey) {
        jdbc.update("""
                INSERT INTO daily_visitors(date_key,visitor_count) VALUES (:dateKey,1)
                ON CONFLICT (date_key) DO UPDATE SET visitor_count=daily_visitors.visitor_count+1,
                    updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey));
        jdbc.update("""
                INSERT INTO park_visitors(date_key,park_key,visitor_count) VALUES (:dateKey,:parkKey,1)
                ON CONFLICT (date_key,park_key) DO UPDATE SET visitor_count=park_visitors.visitor_count+1,
                    updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey, "parkKey", parkKey));
        jdbc.update("""
                INSERT INTO hourly_visitors(date_key,hour_number,visitor_count) VALUES (:dateKey,:hour,1)
                ON CONFLICT (date_key,hour_number) DO UPDATE SET visitor_count=hourly_visitors.visitor_count+1,
                    updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey, "hour", hour));
        upsertDailyMetrics(dateKey, parkKey, 0, BigDecimal.ZERO, 0, 1, 0, 0, 1);
    }

    private void upsertDailyMetrics(int dateKey, long parkKey, long orders, BigDecimal revenue,
                                    long sales, long visitors, long incidents, long maintenance, long usages) {
        jdbc.update("""
                INSERT INTO fact_daily_metrics(date_key,park_key,order_count,gross_revenue,tickets_sold,
                    visitor_count,incident_count,maintenance_count,ticket_usage_count)
                VALUES (:dateKey,:parkKey,:orders,:revenue,:sales,:visitors,:incidents,:maintenance,:usages)
                ON CONFLICT (date_key,park_key) DO UPDATE SET
                    order_count=fact_daily_metrics.order_count+EXCLUDED.order_count,
                    gross_revenue=fact_daily_metrics.gross_revenue+EXCLUDED.gross_revenue,
                    tickets_sold=fact_daily_metrics.tickets_sold+EXCLUDED.tickets_sold,
                    visitor_count=fact_daily_metrics.visitor_count+EXCLUDED.visitor_count,
                    incident_count=fact_daily_metrics.incident_count+EXCLUDED.incident_count,
                    maintenance_count=fact_daily_metrics.maintenance_count+EXCLUDED.maintenance_count,
                    ticket_usage_count=fact_daily_metrics.ticket_usage_count+EXCLUDED.ticket_usage_count,
                    updated_at=CURRENT_TIMESTAMP
                """, Map.of("dateKey", dateKey, "parkKey", parkKey, "orders", orders, "revenue", revenue,
                "sales", sales, "visitors", visitors, "incidents", incidents, "maintenance", maintenance,
                "usages", usages));
    }

    private long dimension(String table, String keyColumn, String idColumn, String nameColumn,
                           String externalId, String name) {
        if ("UNKNOWN".equals(externalId)) return 0L;
        String insert = "INSERT INTO " + table + "(" + idColumn + "," + nameColumn + ") VALUES (:id,:name) " +
                "ON CONFLICT (" + idColumn + ") DO UPDATE SET " + nameColumn + "=EXCLUDED." + nameColumn;
        jdbc.update(insert, Map.of("id", externalId, "name", name));
        return key("SELECT " + keyColumn + " FROM " + table + " WHERE " + idColumn + "=:id", externalId);
    }

    private long key(String sql, String id) {
        Long value = jdbc.queryForObject(sql, Map.of("id", id), Long.class);
        if (value == null) throw new IllegalStateException("Dimension lookup returned null for " + id);
        return value;
    }

    private MapSqlParameterSource base(String eventId, int dateKey, int timeKey, long parkKey,
                                       LocalDateTime occurredAt) {
        return new MapSqlParameterSource().addValue("eventId", eventId).addValue("dateKey", dateKey)
                .addValue("timeKey", timeKey).addValue("parkKey", parkKey).addValue("occurredAt", occurredAt);
    }
}
