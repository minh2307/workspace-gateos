package com.smartpark.domain.chat.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.chat.model.*;
import com.smartpark.domain.chat.model.ChatEnums.ChatMode;
import com.smartpark.domain.forecast.entity.*;
import com.smartpark.domain.forecast.model.ForecastEnums.RequestStatus;
import com.smartpark.domain.forecast.repository.*;
import com.smartpark.domain.park.entity.*;
import com.smartpark.domain.park.repository.*;
import com.smartpark.domain.promotion.entity.Promotion;
import com.smartpark.domain.promotion.repository.PromotionRepository;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import com.smartpark.domain.order.entity.PaymentMethod;
import com.smartpark.domain.order.repository.PaymentMethodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;

@Service
public class ChatContextBuilder {
    private final ParkRepository parks;
    private final ZoneRepository zones;
    private final TicketTypeRepository ticketTypes;
    private final PromotionRepository promotions;
    private final PaymentMethodRepository paymentMethods;
    private final KnowledgeRetrievalService knowledge;
    private final ForecastRequestRepository forecastRequests;
    private final ForecastResultRepository forecastResults;
    private final ObjectMapper mapper;
    private final JdbcTemplate analytics;

    public ChatContextBuilder(ParkRepository parks, ZoneRepository zones, TicketTypeRepository ticketTypes,
                              PromotionRepository promotions, PaymentMethodRepository paymentMethods,
                              KnowledgeRetrievalService knowledge,
                              ForecastRequestRepository forecastRequests, ForecastResultRepository forecastResults,
                              ObjectMapper mapper, @Qualifier("analyticsJdbcTemplate") JdbcTemplate analytics) {
        this.parks = parks; this.zones = zones; this.ticketTypes = ticketTypes; this.promotions = promotions;
        this.paymentMethods = paymentMethods;
        this.knowledge = knowledge; this.forecastRequests = forecastRequests; this.forecastResults = forecastResults;
        this.mapper = mapper; this.analytics = analytics;
    }

    @Transactional(readOnly = true)
    public ChatContext build(ChatMode mode, String question) {
        List<KnowledgeSnippet> snippets = knowledge.retrieve(question, mode);
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("knowledge", snippets);
        List<String> sources = new ArrayList<>(snippets.stream().map(KnowledgeSnippet::sourceId).toList());
        if (mode == ChatMode.ADMIN) {
            addAdminFacts(facts, sources);
            addForecast(facts, sources);
        } else if (mode == ChatMode.ANALYTICS) {
            addAdminFacts(facts, sources);
        } else if (mode == ChatMode.FORECAST) {
            addForecast(facts, sources);
        } else if (mode == ChatMode.CUSTOMER) {
            addCustomerFacts(facts, sources, ChatIntentClassifier.classify(question));
        }
        return new ChatContext(facts, List.copyOf(sources));
    }

    private void addCustomerFacts(Map<String, Object> facts, List<String> sources, ChatIntentClassifier.Intent intent) {
        if (intent == ChatIntentClassifier.Intent.PAYMENT) {
            facts.put("paymentMethods", paymentMethods.findByStatus(PaymentMethod.PaymentMethodStatus.ACTIVE).stream()
                    .map(method -> Map.of("code", method.getCode(), "name", method.getName(),
                            "provider", Objects.toString(method.getProvider(), method.getCode()))).toList());
            sources.add("BUSINESS:PAYMENT_METHODS");
            return;
        }
        if (intent == ChatIntentClassifier.Intent.REFUND || intent == ChatIntentClassifier.Intent.GENERAL) return;
        List<Park> activeParks = parks.findByStatus(Park.ParkStatus.ACTIVE);
        List<Long> parkIds = activeParks.stream().map(Park::getId).toList();
        facts.put("parks", activeParks.stream().map(p -> Map.of(
                "id", p.getId(), "code", p.getCode(), "name", p.getName(),
                "openTime", Objects.toString(p.getOpenTime(), "unknown"),
                "closeTime", Objects.toString(p.getCloseTime(), "unknown"),
                "status", p.getStatus().name())).toList());
        sources.add("BUSINESS:PARKS");
        if (intent == ChatIntentClassifier.Intent.HOURS) return;
        if (intent == ChatIntentClassifier.Intent.PARKS) {
            facts.put("zones", parkIds.isEmpty() ? List.of() : zones.findByParkIdIn(parkIds).stream()
                    .filter(z -> z.getStatus() == Zone.ZoneStatus.ACTIVE)
                    .map(z -> Map.of("code", z.getCode(), "name", z.getName(), "parkId", z.getPark().getId())).toList());
            sources.add("BUSINESS:ZONES");
            return;
        }
        facts.put("ticketTypes", parkIds.stream().flatMap(id -> ticketTypes.findByParkIdAndStatus(id, TicketType.TicketTypeStatus.ACTIVE).stream())
                .map(t -> Map.of("name", t.getName(), "standardPrice", t.getStandardPrice())).toList());
        sources.add("BUSINESS:TICKET_TYPES");
    }

    private void addAdminFacts(Map<String, Object> facts, List<String> sources) {
        try {
            facts.put("kpi", analytics.queryForMap("SELECT * FROM analytics.vw_analytics_kpi"));
            facts.put("parkRevenue", analytics.queryForList("""
                    SELECT p.park_name, SUM(r.gross_revenue) gross_revenue, SUM(r.payment_count) payment_count
                    FROM analytics.park_revenue r JOIN analytics.dim_park p USING(park_key)
                    WHERE r.date_key >= TO_CHAR(DATE_TRUNC('month', CURRENT_DATE), 'YYYYMMDD')::INTEGER
                    GROUP BY p.park_name ORDER BY gross_revenue DESC LIMIT 10"""));
            facts.put("parkVisitors", analytics.queryForList("""
                    SELECT p.park_name, SUM(v.visitor_count) visitor_count
                    FROM analytics.park_visitors v JOIN analytics.dim_park p USING(park_key)
                    WHERE v.date_key >= TO_CHAR(DATE_TRUNC('month', CURRENT_DATE), 'YYYYMMDD')::INTEGER
                    GROUP BY p.park_name ORDER BY visitor_count DESC LIMIT 10"""));
            facts.put("ticketPopularity", analytics.queryForList("""
                    SELECT t.ticket_type_name, SUM(s.tickets_sold) tickets_sold, SUM(s.gross_revenue) gross_revenue
                    FROM analytics.ticket_sales_summary s JOIN analytics.dim_ticket_type t USING(ticket_type_key)
                    WHERE s.date_key >= TO_CHAR(DATE_TRUNC('month', CURRENT_DATE), 'YYYYMMDD')::INTEGER
                    GROUP BY t.ticket_type_name ORDER BY tickets_sold DESC LIMIT 10"""));
            facts.put("operations", analytics.queryForMap("""
                    SELECT COUNT(*) FILTER (WHERE i.status NOT IN ('RESOLVED','CLOSED')) unresolved_incidents,
                           (SELECT COUNT(*) FROM analytics.fact_maintenance m WHERE m.status NOT IN ('COMPLETED','CLOSED')) open_maintenance
                    FROM analytics.fact_incidents i"""));
            Map<String, Object> coverage = analytics.queryForMap("""
                    SELECT (SELECT COUNT(*) FROM analytics.fact_payments) payment_facts,
                           (SELECT COUNT(*) FROM analytics.fact_ticket_sales) ticket_sale_facts,
                           (SELECT COUNT(*) FROM analytics.fact_incidents) incident_facts,
                           (SELECT COUNT(*) FROM analytics.fact_maintenance) maintenance_facts,
                           (SELECT COUNT(*) FROM analytics.fact_daily_metrics) daily_metric_rows
                    """);
            facts.put("analyticsCoverage", coverage);
            long factRows = coverage.values().stream()
                    .filter(Number.class::isInstance)
                    .map(Number.class::cast)
                    .mapToLong(Number::longValue)
                    .sum();
            facts.put("dataStatus", factRows > 0 ? "AVAILABLE" : "INSUFFICIENT_DATA");
            sources.addAll(List.of("ANALYTICS:VW_KPI", "ANALYTICS:PARK_REVENUE",
                    "ANALYTICS:PARK_VISITORS", "ANALYTICS:TICKET_SALES", "ANALYTICS:OPERATIONS"));
        } catch (RuntimeException ex) {
            facts.put("analyticsStatus", "UNAVAILABLE");
            facts.put("dataStatus", "INSUFFICIENT_DATA");
        }
    }

    private void addForecast(Map<String, Object> facts, List<String> sources) {
        forecastRequests.findFirstByStatusInOrderByCompletedAtDesc(List.of(RequestStatus.COMPLETED, RequestStatus.FALLBACK_COMPLETED))
                .ifPresent(request -> {
                    List<ForecastResultEntity> values = forecastResults.findByRequestIdOrderByForecastDate(request.getId());
                    facts.put("latestForecast", Map.of(
                            "forecastCode", request.getForecastCode(), "type", request.getForecastType().name(),
                            "parkId", request.getParkId(), "from", request.getForecastFrom(), "to", request.getForecastTo(),
                            "predictions", values.stream().map(v -> forecastValue(v)).toList()));
                    facts.put("dataStatus", values.isEmpty() ? "INSUFFICIENT_DATA" : "AVAILABLE");
                    sources.add("FORECAST:" + request.getForecastCode());
                });
        facts.putIfAbsent("dataStatus", "INSUFFICIENT_DATA");
    }

    private Map<String, Object> forecastValue(ForecastResultEntity v) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("date", v.getForecastDate()); value.put("expectedValue", v.getExpectedValue());
        value.put("lowerBound", v.getLowerBound()); value.put("upperBound", v.getUpperBound());
        value.put("confidence", v.getConfidence()); value.put("riskLevel", v.getRiskLevel());
        try { value.put("peakHours", mapper.readValue(Objects.toString(v.getPeakHoursJson(), "[]"), new TypeReference<List<String>>() {})); }
        catch (Exception ignored) { value.put("peakHours", List.of()); }
        return value;
    }
}
