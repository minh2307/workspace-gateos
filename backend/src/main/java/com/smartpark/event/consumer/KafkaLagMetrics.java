package com.smartpark.event.consumer;

import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Component
public class KafkaLagMetrics implements AutoCloseable {
 private static final List<String> GROUPS=List.of("smartpark-email","smartpark-audit","smartpark-analytics","smartpark-loyalty","smartpark-ticket-audit");
 private final AdminClient admin; private final AtomicLong lag=new AtomicLong();
 public KafkaLagMetrics(KafkaProperties properties,MeterRegistry registry){admin=AdminClient.create(properties.buildAdminProperties(null));registry.gauge("consumer_lag",lag);}
 @Scheduled(fixedDelayString="${smartpark.kafka.lag-poll-delay-ms:30000}")
 public void refresh(){try{long total=0;for(String group:GROUPS){var offsets=admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get();
   if(offsets.isEmpty())continue;Set<TopicPartition> partitions=offsets.keySet();var latest=admin.listOffsets(partitions.stream().collect(Collectors.toMap(p->p,p->org.apache.kafka.clients.admin.OffsetSpec.latest()))).all().get();
   for(var entry:offsets.entrySet()) total+=Math.max(0,latest.get(entry.getKey()).offset()-entry.getValue().offset());}lag.set(total);}catch(Exception ignored){/* broker-down is represented by outbox metrics; retain last known lag */}}
 @Override public void close(){admin.close();}
}
