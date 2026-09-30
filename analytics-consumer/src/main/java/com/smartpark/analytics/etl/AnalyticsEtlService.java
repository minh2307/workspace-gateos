package com.smartpark.analytics.etl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.analytics.config.AnalyticsKafkaConfiguration;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;

@Service
public class AnalyticsEtlService {
    private final ObjectMapper objectMapper;
    private final AnalyticsWarehouseRepository warehouse;
    private final ZoneId analyticsZone;

    public AnalyticsEtlService(ObjectMapper objectMapper, AnalyticsWarehouseRepository warehouse) {
        this.objectMapper = objectMapper;
        this.warehouse = warehouse;
        this.analyticsZone = ZoneId.of("Asia/Ho_Chi_Minh");
    }

    @Transactional
    public EtlResult load(String eventId, String eventType, String topic, String json, long kafkaTimestamp) {
        JsonNode payload = parse(json);
        LocalDateTime occurredAt = occurredAt(payload, kafkaTimestamp);
        if (!warehouse.claim(eventId, eventType, topic, occurredAt)) return EtlResult.duplicateEvent();

        int dateKey = warehouse.ensureDate(occurredAt.toLocalDate());
        int timeKey = warehouse.ensureTime(occurredAt);
        long parkKey = warehouse.park(payload);
        long zoneKey = warehouse.zone(payload, parkKey);
        long ticketTypeKey = warehouse.ticketType(payload);
        long segmentKey = warehouse.customerSegment(payload);
        long paymentMethodKey = warehouse.paymentMethod(payload);
        long attractionKey = warehouse.attraction(payload, parkKey, zoneKey);

        int facts = switch (topic) {
            case AnalyticsKafkaConfiguration.PAYMENT_SUCCESS -> warehouse.insertPayment(eventId, payload, dateKey,
                    timeKey, parkKey, segmentKey, paymentMethodKey, occurredAt);
            case AnalyticsKafkaConfiguration.TICKET_ISSUED -> warehouse.insertTicketSale(eventId, payload, dateKey,
                    timeKey, parkKey, zoneKey, ticketTypeKey, segmentKey, occurredAt);
            case AnalyticsKafkaConfiguration.TICKET_USED -> warehouse.insertTicketUsage(eventId, payload, dateKey,
                    timeKey, parkKey, zoneKey, ticketTypeKey, segmentKey, attractionKey, occurredAt);
            case AnalyticsKafkaConfiguration.INCIDENT_CREATED -> warehouse.insertIncident(eventId, payload, dateKey,
                    timeKey, parkKey, zoneKey, attractionKey, occurredAt);
            case AnalyticsKafkaConfiguration.MAINTENANCE_CREATED -> warehouse.insertMaintenance(eventId, payload,
                    dateKey, timeKey, parkKey, zoneKey, attractionKey, occurredAt);
            default -> throw new IllegalArgumentException("Unsupported analytics topic: " + topic);
        };
        return EtlResult.inserted(facts);
    }

    private JsonNode parse(String json) {
        try {
            JsonNode payload = objectMapper.readTree(json);
            if (!payload.isObject()) throw new IllegalArgumentException("Event payload must be a JSON object");
            return payload;
        } catch (Exception error) {
            throw new IllegalArgumentException("Invalid analytics event JSON", error);
        }
    }

    private LocalDateTime occurredAt(JsonNode payload, long kafkaTimestamp) {
        String raw = EventValue.text(payload, null, "occurredAt", "createdAt", "usedAt", "paymentTime");
        if (raw != null) {
            try {
                return OffsetDateTime.parse(raw).atZoneSameInstant(analyticsZone).toLocalDateTime();
            } catch (Exception ignored) {
                try {
                    return LocalDateTime.parse(raw);
                } catch (Exception ignoredAgain) {
                    // Invalid producer timestamps fall back to the immutable Kafka record timestamp.
                }
            }
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(kafkaTimestamp), analyticsZone);
    }
}
