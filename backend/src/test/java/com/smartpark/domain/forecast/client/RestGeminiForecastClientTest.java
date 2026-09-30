package com.smartpark.domain.forecast.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.smartpark.ai.provider.AiProvider;
import com.smartpark.ai.provider.AiProviderException;
import com.smartpark.ai.provider.AiProviderRouter;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.exception.GeminiClientException;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot.Summary;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RestGeminiForecastClientTest {
    private final AiProviderRouter router = mock(AiProviderRouter.class);
    private final RestGeminiForecastClient client = new RestGeminiForecastClient(new ForecastProperties(), new ObjectMapper().registerModule(new JavaTimeModule()), new SimpleMeterRegistry(), router);
    @Test void sendsAggregateFeaturesThroughProviderRouter() {
        when(router.generate(any())).thenReturn(new AiProvider.AiProviderResult("{}", "test-model"));
        assertEquals("{}", client.forecast(snapshot(), "FC-1"));
        verify(router).generate(argThat(request -> request.prompt().contains("VISITOR_DAILY") && request.prompt().contains("response") == false));
    }
    @Test void mapsRetryableProviderFailure() {
        when(router.generate(any())).thenThrow(new AiProviderException("AI_RATE_LIMITED", "limited", true));
        GeminiClientException error = assertThrows(GeminiClientException.class, () -> client.forecast(snapshot(), "FC-2"));
        assertEquals("AI_RATE_LIMITED", error.getErrorCode()); assertTrue(error.isRetryable());
    }
    private ForecastFeatureSnapshot snapshot() {
        LocalDate d = LocalDate.of(2026, 7, 1);
        return new ForecastFeatureSnapshot(1L, ForecastType.VISITOR_DAILY, d.minusDays(14), d.minusDays(1), d, d.plusDays(1), List.of(), new Summary(100, 1000, 90, 80, 150, 100, 2, .1, 15, Map.of()));
    }
}
