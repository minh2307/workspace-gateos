package com.smartpark.analytics.monitoring;

import com.smartpark.analytics.config.AnalyticsKafkaConfiguration;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Component
public class AnalyticsConsumerLagMetrics implements AutoCloseable {
    private final AdminClient admin;
    private final AtomicLong lag = new AtomicLong();

    public AnalyticsConsumerLagMetrics(KafkaProperties properties, MeterRegistry registry) {
        this.admin = AdminClient.create(properties.buildAdminProperties(null));
        registry.gauge("analytics_consumer_lag", lag);
    }

    @Scheduled(fixedDelayString = "${smartpark.analytics.lag-poll-delay-ms:10000}")
    public void refresh() {
        try {
            var offsets = admin.listConsumerGroupOffsets(AnalyticsKafkaConfiguration.CONSUMER_GROUP)
                    .partitionsToOffsetAndMetadata().get();
            if (offsets.isEmpty()) {
                lag.set(0L);
                return;
            }
            Set<TopicPartition> partitions = offsets.keySet();
            Map<TopicPartition, org.apache.kafka.clients.admin.ListOffsetsResult.ListOffsetsResultInfo> latest = admin
                    .listOffsets(partitions.stream().collect(Collectors.toMap(p -> p, p -> OffsetSpec.latest())))
                    .all().get();
            long total = offsets.entrySet().stream()
                    .mapToLong(entry -> Math.max(0L,
                            latest.get(entry.getKey()).offset() - entry.getValue().offset()))
                    .sum();
            lag.set(total);
        } catch (Exception brokerUnavailable) {
            // Keep the previous value. Health and Kafka client metrics expose broker availability separately.
        }
    }

    @Override
    public void close() {
        admin.close();
    }
}
