package com.smartpark.domain.forecast.model;

import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record GeminiForecastOutput(ForecastType forecastType, Long parkId,
                                    List<Prediction> predictions, String summary,
                                    List<String> recommendations) {
    public record Prediction(LocalDate date, BigDecimal expectedValue, BigDecimal lowerBound,
                             BigDecimal upperBound, BigDecimal confidence,
                             List<String> peakHours, String riskLevel) {}
}
