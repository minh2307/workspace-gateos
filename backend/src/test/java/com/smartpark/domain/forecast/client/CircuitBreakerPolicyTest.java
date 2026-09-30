package com.smartpark.domain.forecast.client;

import io.github.resilience4j.circuitbreaker.*;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CircuitBreakerPolicyTest {
    @Test
    void opensAfterConfiguredFailureThreshold() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom().slidingWindowSize(5).minimumNumberOfCalls(5)
                .failureRateThreshold(50).build();
        CircuitBreaker breaker = CircuitBreaker.of("geminiForecast-test", config);
        for (int i = 0; i < 5; i++) {
            try { breaker.executeRunnable(() -> { throw new IllegalStateException("upstream"); }); }
            catch (IllegalStateException ignored) { }
        }
        assertEquals(CircuitBreaker.State.OPEN, breaker.getState());
        assertThrows(CallNotPermittedException.class, () -> breaker.executeRunnable(() -> {}));
    }
}
