package com.smartpark.event.consumer;
import lombok.RequiredArgsConstructor; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
@Service @RequiredArgsConstructor
public class IdempotentConsumer {
 private final ProcessedEventRepository repository;
 @Transactional public boolean execute(String eventId,String consumer,String eventType,Runnable action){
   var key=new ProcessedEvent.Key(eventId,consumer); if(repository.existsById(key))return false;
   action.run(); repository.save(ProcessedEvent.builder().eventId(eventId).consumerName(consumer).eventType(eventType).processedAt(LocalDateTime.now()).build()); return true;
 }
}
