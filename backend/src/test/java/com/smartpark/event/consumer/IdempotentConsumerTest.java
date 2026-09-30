package com.smartpark.event.consumer;
import org.junit.jupiter.api.Test; import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*; import static org.mockito.Mockito.*;
class IdempotentConsumerTest {
 @Test void duplicateDeliveryIsNoOp(){var repository=mock(ProcessedEventRepository.class);var consumer=new IdempotentConsumer(repository);var calls=new AtomicInteger();
  when(repository.existsById(any())).thenReturn(false,true);
  assertTrue(consumer.execute("event-1","email","notification.email.requested",calls::incrementAndGet));
  assertFalse(consumer.execute("event-1","email","notification.email.requested",calls::incrementAndGet));
  assertEquals(1,calls.get());verify(repository,times(1)).save(any());}
 @Test void failedSideEffectIsNotMarkedProcessed(){var repository=mock(ProcessedEventRepository.class);var consumer=new IdempotentConsumer(repository);
  assertThrows(IllegalStateException.class,()->consumer.execute("event-2","audit","payment.success",()->{throw new IllegalStateException("retry");}));
  verify(repository,never()).save(any());}
}
