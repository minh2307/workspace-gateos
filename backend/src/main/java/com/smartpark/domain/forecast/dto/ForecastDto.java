package com.smartpark.domain.forecast.dto;

import com.smartpark.domain.forecast.model.ForecastEnums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public final class ForecastDto {
    private ForecastDto() {}

    public record CreateRequest(
            @NotNull @Positive Long parkId,
            @NotNull ForecastType forecastType,
            @NotNull LocalDate forecastFrom,
            @NotNull LocalDate forecastTo,
            @NotNull @Min(14) @Max(365) Integer historyDays) {}

    public record Prediction(LocalDate date, BigDecimal expectedValue, BigDecimal lowerBound,
                             BigDecimal upperBound, BigDecimal confidence, List<String> peakHours,
                             String riskLevel) {}

    public record Response(String forecastCode, ForecastType forecastType, Long parkId,
                           RequestStatus status, ForecastSource source, String modelName,
                           LocalDate forecastFrom, LocalDate forecastTo, List<Prediction> predictions,
                           String summary, List<String> recommendations, String errorCode,
                           String errorMessage, LocalDateTime requestedAt, LocalDateTime completedAt,
                           LocalDate dataThrough, Long warehouseLagDays, LocalDate historyFrom,
                           LocalDate historyTo, Integer qualifyingDayCount, String forecastMethod,
                           String explanationProvider) {
        public Response(String forecastCode, ForecastType forecastType, Long parkId, RequestStatus status,
                        ForecastSource source, String modelName, LocalDate forecastFrom, LocalDate forecastTo,
                        List<Prediction> predictions, String summary, List<String> recommendations, String errorCode,
                        String errorMessage, LocalDateTime requestedAt, LocalDateTime completedAt) {
            this(forecastCode, forecastType, parkId, status, source, modelName, forecastFrom, forecastTo, predictions,
                    summary, recommendations, errorCode, errorMessage, requestedAt, completedAt, null, null,
                    null, null, null, null, null);
        }
    }

    public record DashboardSummary(long pending, long completed, long fallbackCompleted,
                                   long insufficientData, long failed) {}
}
