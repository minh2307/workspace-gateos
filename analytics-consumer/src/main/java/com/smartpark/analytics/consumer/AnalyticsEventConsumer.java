package com.smartpark.analytics.consumer;

import com.smartpark.analytics.config.AnalyticsKafkaConfiguration;
import com.smartpark.analytics.etl.AnalyticsEtlService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class AnalyticsEventConsumer {
    private final AnalyticsEtlService etl;
    private final MeterRegistry metrics;
    private final Counter insertTotal;
    private final Counter insertFailed;
    private final Counter factInsertRate;
    private final Counter duplicateTotal;
    private final Timer etlDuration;

    public AnalyticsEventConsumer(AnalyticsEtlService etl, MeterRegistry metrics) {
        this.etl = etl;
        this.metrics = metrics;
        this.insertTotal = metrics.counter("analytics_insert_total");
        this.insertFailed = metrics.counter("analytics_insert_failed");
        this.factInsertRate = metrics.counter("fact_insert_rate");
        this.duplicateTotal = metrics.counter("analytics_duplicate_total");
        this.etlDuration = metrics.timer("etl_duration");
    }

    @KafkaListener(topics = {
            AnalyticsKafkaConfiguration.PAYMENT_SUCCESS,
            AnalyticsKafkaConfiguration.TICKET_ISSUED,
            AnalyticsKafkaConfiguration.TICKET_USED,
            AnalyticsKafkaConfiguration.MAINTENANCE_CREATED,
            AnalyticsKafkaConfiguration.INCIDENT_CREATED
    }, groupId = AnalyticsKafkaConfiguration.CONSUMER_GROUP)
    public void consume(String json,
                        @Header("event_id") String eventId,
                        @Header(value = "event_type", required = false) String eventType,
                        @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                        @Header(KafkaHeaders.RECEIVED_TIMESTAMP) long kafkaTimestamp) {
        long started = System.nanoTime();
        try {
            var result = etl.load(eventId, eventType == null ? topic : eventType, topic, json, kafkaTimestamp);
            if (result.duplicate()) {
                duplicateTotal.increment();
            } else {
                insertTotal.increment();
                factInsertRate.increment(result.factRows());
                metrics.counter("analytics_topic_insert_total", "topic", topic).increment();
            }
        } catch (RuntimeException failure) {
            insertFailed.increment();
            throw failure;
        } finally {
            etlDuration.record(System.nanoTime() - started, TimeUnit.NANOSECONDS);
        }
    }
}
