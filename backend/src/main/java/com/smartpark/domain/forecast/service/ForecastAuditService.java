package com.smartpark.domain.forecast.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.audit.entity.AuditLog;
import com.smartpark.domain.audit.repository.AuditLogRepository;
import com.smartpark.domain.forecast.entity.ForecastRequestEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForecastAuditService {
    private final AuditLogRepository repository;
    private final ObjectMapper mapper;

    public void record(String action, ForecastRequestEntity request, String source, String model, Long durationMs) {
        try {
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("forecastCode", request.getForecastCode());
            values.put("type", request.getForecastType());
            values.put("parkId", request.getParkId());
            values.put("status", request.getStatus());
            values.put("source", source);
            values.put("model", model);
            values.put("durationMs", durationMs);
            repository.save(AuditLog.builder()
                    .userId(request.getRequestedBy().getId()).action(action)
                    .targetTable("forecast_requests").recordId(request.getId())
                    .newValues(mapper.writeValueAsString(values)).createdAt(LocalDateTime.now()).build());
        } catch (Exception ex) {
            log.error("Forecast audit insert failed for action={} code={}", action, request.getForecastCode(), ex);
        }
    }
}
