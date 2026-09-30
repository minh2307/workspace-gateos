package com.smartpark.event.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service @RequiredArgsConstructor
public class OutboxService {
    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxEvent append(String topic,String eventType,String aggregateType,Object aggregateId,Map<String,?> payload) {
        try {
            return repository.save(OutboxEvent.builder().aggregateType(aggregateType).aggregateId(String.valueOf(aggregateId))
                    .eventType(eventType).topic(topic).payloadJson(objectMapper.writeValueAsString(payload))
                    .headersJson("{\"schemaVersion\":1}").build());
        } catch (JsonProcessingException e) { throw new IllegalArgumentException("Event payload is not serializable",e); }
    }
}
