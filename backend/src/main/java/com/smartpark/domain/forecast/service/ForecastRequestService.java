package com.smartpark.domain.forecast.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.common.exception.*;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.dto.ForecastDto;
import com.smartpark.domain.forecast.dto.ForecastDto.*;
import com.smartpark.domain.forecast.entity.*;
import com.smartpark.domain.forecast.model.ForecastEnums.*;
import com.smartpark.domain.forecast.repository.*;
import com.smartpark.security.CurrentUserService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ForecastRequestService {
    private final ForecastRequestRepository requests;
    private final ForecastResultRepository results;
    private final ForecastFeatureBuilder featureBuilder;
    private final CurrentUserService currentUserService;
    private final ForecastProperties properties;
    private final ForecastAuditService audit;
    private final ObjectMapper mapper;
    private final MeterRegistry metrics;

    @Transactional
    public Response create(CreateRequest input) { return createInternal(input, false, null); }

    @Transactional
    public Response rerun(String code) {
        ForecastRequestEntity prior = getEntity(code);
        CreateRequest input = new CreateRequest(prior.getParkId(), prior.getForecastType(), prior.getForecastFrom(),
                prior.getForecastTo(), prior.getHistoryDays());
        Response response = createInternal(input, true, prior);
        ForecastRequestEntity created = getEntity(response.forecastCode());
        audit.record("FORECAST_RERUN", created, null, null, null);
        return response;
    }

    private Response createInternal(CreateRequest input, boolean force, ForecastRequestEntity prior) {
        validate(input);
        User user = currentUserService.currentUser();
        long recent = requests.countByRequestedByIdAndRequestedAtAfter(user.getId(), LocalDateTime.now().minusHours(1));
        if (recent >= properties.getMaxRequestsPerUserHour()) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "FORECAST_RATE_LIMITED", "Forecast request limit reached");
        }
        String hash = hash(input);
        if (!force) {
            Optional<ForecastRequestEntity> cached = requests
                    .findFirstByInputHashAndRequestedAtAfterAndStatusInOrderByRequestedAtDesc(hash,
                            LocalDateTime.now().minusHours(properties.getCacheHours()),
                            List.of(RequestStatus.PENDING, RequestStatus.PROCESSING, RequestStatus.COMPLETED,
                                    RequestStatus.FALLBACK_COMPLETED, RequestStatus.INSUFFICIENT_DATA));
            if (cached.isPresent()) return toResponse(cached.get());
        }
        ForecastRequestEntity entity = ForecastRequestEntity.builder()
                .forecastCode(code()).forecastType(input.forecastType()).parkId(input.parkId())
                .forecastFrom(input.forecastFrom()).forecastTo(input.forecastTo()).historyDays(input.historyDays())
                .status(RequestStatus.PENDING).requestedBy(user).requestedAt(LocalDateTime.now()).inputHash(hash).build();
        requests.save(entity);
        metrics.counter("forecast_request_total", "type", input.forecastType().name()).increment();
        audit.record("FORECAST_REQUESTED", entity, null, null, null);
        return toResponse(entity);
    }

    private void validate(CreateRequest input) {
        if (!properties.isEnabled()) throw new BusinessException("FORECAST_DISABLED", "Forecast module is disabled");
        if (input.forecastFrom().isAfter(input.forecastTo())) throw new BusinessException("FORECAST_DATE_RANGE", "forecastFrom must not be after forecastTo");
        long horizon = input.forecastFrom().datesUntil(input.forecastTo().plusDays(1)).count();
        if (horizon > properties.getMaxHorizonDays()) throw new BusinessException("FORECAST_HORIZON", "Forecast horizon exceeds " + properties.getMaxHorizonDays() + " days");
        if (input.historyDays() < properties.getMinHistoryDays() || input.historyDays() > properties.getMaxHistoryDays())
            throw new BusinessException("FORECAST_HISTORY", "historyDays outside configured range");
        if (!featureBuilder.parkExists(input.parkId())) throw new ResourceNotFoundException("Analytics park", input.parkId());
    }

    @Transactional(readOnly = true)
    public Response get(String code) { return toResponse(getEntity(code)); }

    @Transactional(readOnly = true)
    public Page<Response> list(Pageable pageable) { return requests.findAllByOrderByRequestedAtDesc(pageable).map(this::toResponse); }

    @Transactional(readOnly = true)
    public Response latest() {
        return requests.findFirstByStatusInOrderByCompletedAtDesc(List.of(RequestStatus.COMPLETED, RequestStatus.FALLBACK_COMPLETED))
                .map(this::toResponse).orElseThrow(() -> new ResourceNotFoundException("Forecast", "latest"));
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary() {
        return new DashboardSummary(requests.countByStatus(RequestStatus.PENDING), requests.countByStatus(RequestStatus.COMPLETED),
                requests.countByStatus(RequestStatus.FALLBACK_COMPLETED), requests.countByStatus(RequestStatus.INSUFFICIENT_DATA),
                requests.countByStatus(RequestStatus.FAILED));
    }

    ForecastRequestEntity getEntity(String code) {
        return requests.findByForecastCode(code).orElseThrow(() -> new ResourceNotFoundException("Forecast", code));
    }

    Response toResponse(ForecastRequestEntity request) {
        List<ForecastResultEntity> stored = request.getId() == null ? List.of() : results.findByRequestIdOrderByForecastDate(request.getId());
        List<Prediction> predictions = stored.stream().map(r -> new Prediction(r.getForecastDate(), r.getExpectedValue(),
                r.getLowerBound(), r.getUpperBound(), r.getConfidence(), readList(r.getPeakHoursJson()), r.getRiskLevel())).toList();
        ForecastResultEntity first = stored.isEmpty() ? null : stored.get(0);
        return new Response(request.getForecastCode(), request.getForecastType(), request.getParkId(), request.getStatus(),
                first == null ? null : first.getSource(), first == null ? null : first.getModelName(), request.getForecastFrom(),
                request.getForecastTo(), predictions, first == null ? null : first.getReasoningSummary(),
                first == null ? List.of() : readList(first.getRecommendationsJson()), request.getErrorCode(),
                request.getErrorMessage(), request.getRequestedAt(), request.getCompletedAt(), request.getDataThrough(),
                request.getWarehouseLagDays(), first == null ? null : historyFrom(first), first == null ? null : historyTo(first),
                request.getQualifyingDayCount(), request.getForecastMethod(), request.getExplanationProvider());
    }

    private LocalDate historyFrom(ForecastResultEntity result) { return historyDate(result.getInputSnapshotJson(), "historyFrom"); }
    private LocalDate historyTo(ForecastResultEntity result) { return historyDate(result.getInputSnapshotJson(), "historyTo"); }
    private LocalDate historyDate(String json, String key) {
        try { return LocalDate.parse(mapper.readTree(json).path(key).asText()); }
        catch (Exception ignored) { return null; }
    }

    private List<String> readList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return mapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception ignored) { return List.of(); }
    }

    private String hash(CreateRequest input) {
        try {
            String canonical = input.parkId() + "|" + input.forecastType() + "|" + input.forecastFrom() + "|" + input.forecastTo() + "|" + input.historyDays();
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    private String code() {
        return "FC-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
