package com.smartpark.domain.forecast.service;

import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot.DailyFeature;
import com.smartpark.domain.forecast.model.GeminiForecastOutput;
import com.smartpark.domain.forecast.model.GeminiForecastOutput.Prediction;
import org.springframework.stereotype.Service;

import java.math.*;
import java.time.LocalDate;
import java.util.*;
import java.util.function.ToDoubleFunction;

@Service
public class StatisticalForecastService {
    public GeminiForecastOutput forecast(ForecastFeatureSnapshot snapshot) {
        List<Prediction> predictions = new ArrayList<>();
        for (LocalDate date = snapshot.forecastFrom(); !date.isAfter(snapshot.forecastTo()); date = date.plusDays(1)) {
            LocalDate targetDate = date;
            List<DailyFeature> sameWeekday = snapshot.daily().stream()
                    .filter(d -> d.dayOfWeek() == targetDate.getDayOfWeek()).toList();
            List<DailyFeature> peers = sameWeekday.stream().skip(Math.max(0, sameWeekday.size() - 8)).toList();
            if (peers.isEmpty()) peers = snapshot.daily();
            double base = peers.stream().mapToDouble(metric(snapshot.forecastType())).average().orElse(0);
            double trendFactor = Math.max(0.75, Math.min(1.25, 1 + snapshot.summary().trendPercent() / 100.0));
            BigDecimal expected = number(base * trendFactor);
            BigDecimal lower = expected.multiply(BigDecimal.valueOf(0.85)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal upper = expected.multiply(BigDecimal.valueOf(1.15)).setScale(4, RoundingMode.HALF_UP);
            int hour = peerPeak(peers, snapshot.summary().dominantPeakHour());
            predictions.add(new Prediction(date, expected, lower, upper, BigDecimal.valueOf(0.62),
                    List.of(String.format("%02d:00-%02d:00", hour, Math.min(23, hour + 2))), risk(expected, upper)));
        }
        return new GeminiForecastOutput(snapshot.forecastType(), snapshot.parkId(), predictions,
                "Statistical decision-support forecast based on same-weekday history.",
                List.of("Review staffing and capacity against the forecast; no automatic operational action is taken."));
    }

    private ToDoubleFunction<DailyFeature> metric(ForecastType type) {
        return switch (type) {
            case REVENUE_DAILY -> d -> d.revenue().doubleValue();
            case TICKET_DEMAND -> DailyFeature::ticketsSold;
            case INCIDENT_RISK -> DailyFeature::incidents;
            case MAINTENANCE_DEMAND -> DailyFeature::maintenance;
            case PEAK_HOUR -> d -> d.peakHour() == null ? 0 : d.peakHour();
            default -> DailyFeature::visitors;
        };
    }

    private int peerPeak(List<DailyFeature> peers, Integer fallback) {
        return peers.stream().filter(d -> d.peakHour() != null)
                .collect(java.util.stream.Collectors.groupingBy(DailyFeature::peakHour, java.util.stream.Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(fallback == null ? 12 : fallback);
    }
    private BigDecimal number(double value) { return BigDecimal.valueOf(Math.max(0, value)).setScale(4, RoundingMode.HALF_UP); }
    private String risk(BigDecimal expected, BigDecimal upper) {
        return expected.signum() == 0 ? "LOW" : upper.divide(expected, 4, RoundingMode.HALF_UP).doubleValue() > 1.2 ? "HIGH" : "MEDIUM";
    }
}
