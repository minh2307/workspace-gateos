package com.smartpark.domain.forecast.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.forecast.client.GeminiForecastClient;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.entity.*;
import com.smartpark.domain.forecast.exception.*;
import com.smartpark.domain.forecast.model.*;
import com.smartpark.domain.forecast.model.ForecastEnums.*;
import com.smartpark.domain.forecast.repository.*;
import io.micrometer.core.instrument.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
@Slf4j
public class ForecastWorker {
    private final ForecastRequestRepository requests;
    private final ForecastResultRepository results;
    private final ForecastFeatureBuilder features;
    private final GeminiForecastClient gemini;
    private final ForecastResponseValidator validator;
    private final StatisticalForecastService fallback;
    private final ForecastProperties properties;
    private final ForecastAuditService audit;
    private final ObjectMapper mapper;
    private final MeterRegistry metrics;
    private final TransactionTemplate transactions;
    private final AtomicInteger processing = new AtomicInteger();
    private final AtomicInteger stuck = new AtomicInteger();

    @PostConstruct
    void registerGauges() {
        Gauge.builder("forecast_processing_count", processing, AtomicInteger::get).register(metrics);
        Gauge.builder("forecast_stuck_count", stuck, AtomicInteger::get).register(metrics);
        metrics.counter("forecast_request_total");
        metrics.counter("forecast_success_total");
        metrics.counter("forecast_fallback_total");
        metrics.counter("forecast_failure_total");
        metrics.timer("forecast_duration_seconds");
    }

    @Scheduled(fixedDelayString = "${smartpark.forecast.worker-poll-delay-ms:1000}")
    @SchedulerLock(name = "forecastWorker", lockAtMostFor = "PT10M", lockAtLeastFor = "PT0.1S")
    public void poll() {
        if (!properties.isEnabled()) return;
        recoverStuck();
        List<Long> ids = requests.findIdsByStatus(RequestStatus.PENDING, PageRequest.of(0, properties.getWorkerBatchSize()));
        ids.forEach(this::process);
    }

    public void recoverStuck() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(properties.getProcessingTimeoutMinutes());
        stuck.set((int) requests.countByStatusAndStartedAtBefore(RequestStatus.PROCESSING, cutoff));
        transactions.executeWithoutResult(s -> requests.recoverStuck(RequestStatus.PROCESSING, RequestStatus.PENDING, cutoff));
    }

    public void process(Long id) {
        ForecastRequestEntity request = transactions.execute(s -> claim(id));
        if (request == null) return;
        processing.incrementAndGet();
        io.micrometer.core.instrument.Timer.Sample timer = io.micrometer.core.instrument.Timer.start(metrics);
        long started = System.nanoTime();
        try {
            ForecastFeatureSnapshot snapshot = features.build(request.getParkId(), request.getForecastType(),
                    request.getForecastFrom(), request.getForecastTo(), request.getHistoryDays());
            // Statistical values are always the source of truth. AI may only add a readable
            // explanation and recommendations to those already deterministic predictions.
            GeminiForecastOutput deterministic = fallback.forecast(snapshot);
            try {
                String raw = gemini.forecast(snapshot, request.getForecastCode());
                GeminiForecastOutput aiNarrative = validator.validate(raw, request);
                GeminiForecastOutput output = new GeminiForecastOutput(deterministic.forecastType(), deterministic.parkId(),
                        deterministic.predictions(), aiNarrative.summary(), aiNarrative.recommendations());
                complete(request.getId(), snapshot, output, ForecastSource.STATISTICAL_FALLBACK,
                        "weighted-same-weekday-v1+" + gemini.modelName(), RequestStatus.COMPLETED, started);
                metrics.counter("forecast_success_total", "type", request.getForecastType().name()).increment();
            } catch (Exception aiFailure) {
                log.warn("AI interpretation unavailable for forecastCode={}, returning deterministic forecast: {}",
                        request.getForecastCode(), aiFailure.getClass().getSimpleName());
                complete(request.getId(), snapshot, deterministic, ForecastSource.STATISTICAL_FALLBACK,
                        "statistical-same-weekday-v1", RequestStatus.FALLBACK_COMPLETED, started);
                metrics.counter("forecast_fallback_total", "reason", failureCode(aiFailure)).increment();
            }
        } catch (InsufficientDataException ex) {
            terminal(request.getId(), RequestStatus.INSUFFICIENT_DATA, "INSUFFICIENT_DATA", ex.getMessage(), started, "FORECAST_FAILED");
        } catch (StaleAnalyticsDataException ex) {
            terminalStale(request.getId(), ex, started);
        } catch (Exception ex) {
            log.error("Forecast processing failed code={}", request.getForecastCode(), ex);
            terminal(request.getId(), RequestStatus.FAILED, "FORECAST_PROCESSING_FAILED", safe(ex.getMessage()), started, "FORECAST_FAILED");
            metrics.counter("forecast_failure_total", "type", request.getForecastType().name()).increment();
        } finally {
            processing.decrementAndGet();
            timer.stop(metrics.timer("forecast_duration_seconds", "type", request.getForecastType().name()));
        }
    }

    private ForecastRequestEntity claim(Long id) {
        ForecastRequestEntity r = requests.findByIdForUpdate(id).orElse(null);
        if (r == null || r.getStatus() != RequestStatus.PENDING) return null;
        r.setStatus(RequestStatus.PROCESSING); r.setStartedAt(LocalDateTime.now());
        return requests.save(r);
    }

    private void complete(Long id, ForecastFeatureSnapshot snapshot, GeminiForecastOutput output,
                          ForecastSource source, String model, RequestStatus status, long started) {
        transactions.executeWithoutResult(tx -> {
            ForecastRequestEntity request = requests.findByIdForUpdate(id).orElseThrow();
            results.deleteByRequestId(id);
            String peaks = "[]", recommendations = "[]", input = "{}";
            try {
                recommendations = mapper.writeValueAsString(output.recommendations());
                input = mapper.writeValueAsString(Map.of("historyFrom", snapshot.historyFrom(), "historyTo", snapshot.historyTo(),
                        "summary", snapshot.summary(), "daily", snapshot.daily()));
            } catch (Exception ex) { throw new IllegalStateException("Could not serialize forecast persistence fields", ex); }
            for (GeminiForecastOutput.Prediction p : output.predictions()) {
                try { peaks = mapper.writeValueAsString(p.peakHours()); }
                catch (Exception ex) { throw new IllegalStateException(ex); }
                results.save(ForecastResultEntity.builder().request(request).forecastDate(p.date()).parkId(request.getParkId())
                        .forecastType(request.getForecastType()).expectedValue(p.expectedValue()).lowerBound(p.lowerBound())
                        .upperBound(p.upperBound()).confidence(p.confidence()).source(source).modelName(model)
                        .riskLevel(p.riskLevel()).peakHoursJson(peaks).recommendationsJson(recommendations)
                        .reasoningSummary(output.summary()).inputSnapshotJson(input).createdAt(LocalDateTime.now()).build());
            }
            request.setStatus(status); request.setCompletedAt(LocalDateTime.now()); request.setErrorCode(null); request.setErrorMessage(null);
            request.setDataThrough(snapshot.dataThrough()); request.setWarehouseLagDays(snapshot.warehouseLagDays());
            request.setQualifyingDayCount(snapshot.qualifyingDayCount()); request.setForecastMethod("weighted-same-weekday-v1");
            request.setExplanationProvider(source == ForecastSource.STATISTICAL_FALLBACK && status == RequestStatus.FALLBACK_COMPLETED ? null : gemini.modelName());
            requests.save(request);
            long duration = Duration.ofNanos(System.nanoTime() - started).toMillis();
            audit.record(source == ForecastSource.GEMINI ? "FORECAST_COMPLETED" : "FORECAST_FALLBACK_USED", request, source.name(), model, duration);
        });
    }

    private void terminal(Long id, RequestStatus status, String code, String message, long started, String action) {
        transactions.executeWithoutResult(tx -> {
            ForecastRequestEntity request = requests.findByIdForUpdate(id).orElseThrow();
            request.setStatus(status); request.setErrorCode(code); request.setErrorMessage(safe(message));
            request.setFailedAt(LocalDateTime.now()); requests.save(request);
            audit.record(action, request, null, null, Duration.ofNanos(System.nanoTime() - started).toMillis());
        });
    }
    private void terminalStale(Long id, StaleAnalyticsDataException ex, long started) {
        transactions.executeWithoutResult(tx -> {
            ForecastRequestEntity request = requests.findByIdForUpdate(id).orElseThrow();
            request.setStatus(RequestStatus.STALE_ANALYTICS_DATA); request.setErrorCode("STALE_ANALYTICS_DATA");
            request.setErrorMessage(safe(ex.getMessage())); request.setDataThrough(ex.getDataThrough());
            request.setWarehouseLagDays(ex.getWarehouseLagDays()); request.setFailedAt(LocalDateTime.now()); requests.save(request);
            audit.record("FORECAST_STALE_ANALYTICS", request, null, null, Duration.ofNanos(System.nanoTime() - started).toMillis());
        });
    }

    private String failureCode(Exception ex) {
        return ex instanceof GeminiClientException g ? g.getErrorCode() : ex instanceof InvalidForecastResponseException ? "AI_INVALID_OUTPUT" : "AI_UNKNOWN";
    }
    private String safe(String value) { return value == null ? "Unknown forecast failure" : value.substring(0, Math.min(500, value.length())); }
}
