package com.smartpark.domain.forecast.service;

import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class StatisticalForecastServiceTest {
    private final StatisticalForecastService service = new StatisticalForecastService();

    @ParameterizedTest
    @EnumSource(value = ForecastType.class, names = {"VISITOR_DAILY", "REVENUE_DAILY", "PEAK_HOUR", "TICKET_DEMAND", "PARK_LOAD"})
    void createsStableNonNegativeFallbackForMandatoryTypes(ForecastType type) {
        LocalDate start = LocalDate.of(2026, 4, 1);
        List<DailyFeature> daily = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            LocalDate d = start.plusDays(i);
            daily.add(new DailyFeature(d, d.getDayOfWeek(), d.getDayOfWeek().getValue() >= 6,
                    100 + i, BigDecimal.valueOf(1000 + i * 10), 90 + i, 15, 0, 0));
        }
        Summary summary = new Summary(130, 1300, 120, 110, 180, 150, 5, .1, 15, Map.of());
        var snapshot = new ForecastFeatureSnapshot(1L, type, start, start.plusDays(59),
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 7), daily, summary);
        var result = service.forecast(snapshot);
        assertEquals(7, result.predictions().size());
        assertTrue(result.predictions().stream().allMatch(p -> p.expectedValue().signum() >= 0 &&
                p.lowerBound().compareTo(p.expectedValue()) <= 0 && p.upperBound().compareTo(p.expectedValue()) >= 0));
    }
}
