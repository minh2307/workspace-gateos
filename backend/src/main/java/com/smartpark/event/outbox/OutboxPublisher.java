package com.smartpark.event.outbox;

import io.micrometer.core.instrument.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.apache.kafka.clients.producer.ProducerRecord;
import java.nio.charset.StandardCharsets;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Component @Slf4j
public class OutboxPublisher {
    private final OutboxEventRepository repository; private final KafkaTemplate<String,String> kafka;
    private final OutboxProperties properties; private final TransactionTemplate tx; private final Counter published;
    public OutboxPublisher(OutboxEventRepository repository,KafkaTemplate<String,String> kafka,OutboxProperties properties,
                           TransactionTemplate tx,MeterRegistry metrics){this.repository=repository;this.kafka=kafka;this.properties=properties;this.tx=tx;
        this.published=Counter.builder("kafka_publish_total").register(metrics);
        Gauge.builder("outbox_pending",repository,r->r.countByStatus(OutboxEvent.Status.NEW)+r.countByStatus(OutboxEvent.Status.FAILED)).register(metrics);
        Gauge.builder("outbox_failed",repository,r->r.countByStatus(OutboxEvent.Status.FAILED)+r.countByStatus(OutboxEvent.Status.DEAD)).register(metrics);}
    @Scheduled(fixedDelayString="${smartpark.outbox.poll-delay-ms:1000}")
    public void publishBatch(){ if(!properties.isEnabled())return; for(var event:repository.findDispatchable(LocalDateTime.now(),PageRequest.of(0,properties.getBatchSize()))) publish(event); }
    void publish(OutboxEvent event){
        try { var record=new ProducerRecord<String,String>(event.getTopic(),event.getAggregateId(),event.getPayloadJson());
            record.headers().add("event_id",event.getEventId().getBytes(StandardCharsets.UTF_8));
            record.headers().add("event_type",event.getEventType().getBytes(StandardCharsets.UTF_8));
            record.headers().add("schema_version","1".getBytes(StandardCharsets.UTF_8));
            kafka.send(record).get(properties.getPublishTimeoutSeconds(), TimeUnit.SECONDS);
            tx.executeWithoutResult(s->{ repository.findById(event.getEventId()).ifPresent(e->{e.setStatus(OutboxEvent.Status.PUBLISHED);e.setPublishedAt(LocalDateTime.now());e.setNextAttemptAt(null);e.setLastError(null);});}); published.increment();
        } catch(Exception failure){ log.warn("Outbox publish failed eventId={} topic={}",event.getEventId(),event.getTopic(),failure);
            tx.executeWithoutResult(s->{repository.findById(event.getEventId()).ifPresent(e->{int attempt=e.getRetryCount()+1;e.setRetryCount(attempt);
                e.setStatus(attempt>=properties.getMaxRetry()?OutboxEvent.Status.DEAD:OutboxEvent.Status.FAILED);
                e.setNextAttemptAt(e.getStatus()==OutboxEvent.Status.DEAD?null:LocalDateTime.now().plusNanos(backoff(attempt)*1_000_000));
                String message=failure.getMessage();e.setLastError(message==null?failure.getClass().getSimpleName():message.substring(0,Math.min(1000,message.length())));});}); }
    }
    long backoff(int attempt){ long multiplier=1L<<Math.min(attempt-1,20); return Math.min(properties.getInitialBackoffMs()*multiplier,3_600_000L); }
}
