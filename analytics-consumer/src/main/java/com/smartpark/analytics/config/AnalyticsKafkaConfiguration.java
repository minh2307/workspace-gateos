package com.smartpark.analytics.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import java.util.List;

@Configuration
public class AnalyticsKafkaConfiguration {
    public static final String PAYMENT_SUCCESS = "payment.success";
    public static final String TICKET_ISSUED = "ticket.issued";
    public static final String TICKET_USED = "ticket.used";
    public static final String MAINTENANCE_CREATED = "maintenance.created";
    public static final String INCIDENT_CREATED = "incident.created";
    public static final String CONSUMER_GROUP = "smartpark-analytics-warehouse";
    public static final List<String> ANALYTICS_TOPICS = List.of(
            PAYMENT_SUCCESS, TICKET_ISSUED, TICKET_USED, MAINTENANCE_CREATED, INCIDENT_CREATED);

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    KafkaAdmin.NewTopics analyticsTopics() {
        NewTopic[] topics = ANALYTICS_TOPICS.stream()
                .flatMap(topic -> List.of(topic(topic), topic(topic + ".DLT")).stream())
                .toArray(NewTopic[]::new);
        return new KafkaAdmin.NewTopics(topics);
    }

    @Bean
    DefaultErrorHandler analyticsErrorHandler(KafkaTemplate<Object, Object> template, MeterRegistry registry) {
        var recoverer = new DeadLetterPublishingRecoverer(template,
                (record, error) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
        var backOff = new ExponentialBackOff(1_000L, 2.0);
        backOff.setMaxInterval(10_000L);
        backOff.setMaxElapsedTime(30_000L);
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.setRetryListeners((record, error, attempt) -> registry
                .counter("analytics_consumer_retry_total", "topic", record.topic()).increment());
        return handler;
    }

    private NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
