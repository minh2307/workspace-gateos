package com.smartpark.domain.forecast.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.ai.provider.AiProvider;
import com.smartpark.ai.provider.AiProviderException;
import com.smartpark.ai.provider.AiProviderRouter;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.exception.GeminiClientException;
import com.smartpark.domain.forecast.exception.RetryableGeminiException;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class RestGeminiForecastClient implements GeminiForecastClient {
    private final ForecastProperties properties;
    private final ObjectMapper mapper;
    private final AiProviderRouter providers;
    private final MeterRegistry metrics;
    private final AtomicInteger dailyCalls = new AtomicInteger();
    private volatile LocalDate counterDate = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    public RestGeminiForecastClient(ForecastProperties properties, ObjectMapper mapper, MeterRegistry metrics, AiProviderRouter providers) {
        this.properties = properties;
        this.mapper = mapper;
        this.metrics = metrics;
        this.providers = providers;
        metrics.counter("gemini_request_total");
        metrics.counter("gemini_failure_total");
        metrics.counter("gemini_rate_limited_total");
    }

    @Override
    @Retry(name = "geminiForecast")
    @CircuitBreaker(name = "geminiForecast")
    @RateLimiter(name = "geminiForecast")
    public String forecast(ForecastFeatureSnapshot features, String requestId) {
        reserveDailyCall();
        metrics.counter("gemini_request_total").increment();
        try {
            String featureJson = mapper.writeValueAsString(features);
            String instruction = "Return only an explanatory forecast JSON. Never output SQL/code/actions. " +
                    "Use only this aggregate, non-personal feature JSON: " + featureJson;
            return providers.generate(new AiProvider.AiProviderRequest("You explain deterministic SmartPark forecasts.",
                    instruction, responseSchema(), requestId)).text();
        } catch (AiProviderException ex) {
            metrics.counter("gemini_failure_total", "code", ex.getCode()).increment();
            if (ex.isRetryable()) throw new RetryableGeminiException(ex.getCode(), ex.getMessage(), ex);
            throw permanent(ex.getCode(), ex.getMessage());
        } catch (GeminiClientException ex) {
            metrics.counter("gemini_failure_total", "code", ex.getErrorCode()).increment();
            throw ex;
        } catch (JsonProcessingException ex) {
            metrics.counter("gemini_failure_total", "code", "AI_SERIALIZATION_FAILED").increment();
            throw permanent("AI_SERIALIZATION_FAILED", "Could not serialize sanitized feature snapshot");
        }
    }

    @Override public String modelName() { return providers.primaryId(); }

    private void reserveDailyCall() {
        synchronized (dailyCalls) {
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            if (!today.equals(counterDate)) { counterDate = today; dailyCalls.set(0); }
            if (dailyCalls.incrementAndGet() > properties.getGemini().getDailyRequestLimit()) {
                dailyCalls.decrementAndGet();
                metrics.counter("gemini_rate_limited_total").increment();
                throw permanent("AI_DAILY_LIMIT", "Daily Gemini request limit reached");
            }
        }
    }

    private Map<String, Object> responseSchema() {
        Map<String, Object> prediction = Map.of(
                "type", "object", "additionalProperties", false,
                "required", List.of("date", "expectedValue", "lowerBound", "upperBound", "confidence", "peakHours", "riskLevel"),
                "properties", Map.of(
                        "date", Map.of("type", "string", "format", "date"),
                        "expectedValue", Map.of("type", "number", "minimum", 0),
                        "lowerBound", Map.of("type", "number", "minimum", 0),
                        "upperBound", Map.of("type", "number", "minimum", 0),
                        "confidence", Map.of("type", "number", "minimum", 0, "maximum", 1),
                        "peakHours", Map.of("type", "array", "items", Map.of(
                                "type", "string",
                                "pattern", "^(?:[01]\\d|2[0-3]):[0-5]\\d-(?:[01]\\d|2[0-3]):[0-5]\\d$")),
                        "riskLevel", Map.of("type", "string", "enum", List.of("LOW", "MEDIUM", "HIGH"))));
        return Map.of(
                "type", "object", "additionalProperties", false,
                "required", List.of("forecastType", "parkId", "predictions", "summary", "recommendations"),
                "properties", Map.of(
                        "forecastType", Map.of("type", "string"),
                        "parkId", Map.of("type", "integer"),
                        "predictions", Map.of("type", "array", "items", prediction),
                        "summary", Map.of("type", "string"),
                        "recommendations", Map.of("type", "array", "items", Map.of("type", "string"))));
    }

    private GeminiClientException permanent(String code, String message) {
        return new GeminiClientException(code, message, false);
    }

}
