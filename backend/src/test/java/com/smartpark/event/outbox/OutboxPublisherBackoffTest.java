package com.smartpark.event.outbox;
import org.junit.jupiter.api.Test; import static org.junit.jupiter.api.Assertions.*;
class OutboxPublisherBackoffTest {
 @Test void backoffIsExponentialAndCapped(){var properties=new OutboxProperties();properties.setInitialBackoffMs(1000);
  var publisher=new OutboxPublisher(org.mockito.Mockito.mock(OutboxEventRepository.class),null,properties,null,new io.micrometer.core.instrument.simple.SimpleMeterRegistry());
  assertEquals(1000,publisher.backoff(1));assertEquals(2000,publisher.backoff(2));assertEquals(3_600_000,publisher.backoff(30));}
}
