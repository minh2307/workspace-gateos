package com.smartpark.domain.forecast.service;

import com.smartpark.domain.forecast.exception.InsufficientDataException;
import com.smartpark.domain.forecast.exception.StaleAnalyticsDataException;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot.DailyFeature;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.ResultSetExtractor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ForecastFeatureBuilderTest {
    @Test
    void summarizesVisitorRevenueTrendSeasonality() {
        ForecastFeatureBuilder builder = new ForecastFeatureBuilder(mock(JdbcTemplate.class));
        List<DailyFeature> rows = rows(21, true);
        var visitor = builder.summarize(rows, ForecastType.VISITOR_DAILY);
        var revenue = builder.summarize(rows, ForecastType.REVENUE_DAILY);
        assertTrue(visitor.averageVisitors() > 0);
        assertTrue(visitor.trendPercent() > 0);
        assertTrue(revenue.averageRevenue() > visitor.averageVisitors());
        assertEquals(7, visitor.weekdaySeasonality().size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsInsufficientAnalyticsBeforeGemini() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), anyLong())).thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), any(Object[].class))).thenReturn(rows(13, true));
        ForecastFeatureBuilder builder = new ForecastFeatureBuilder(jdbc);
        assertThrows(InsufficientDataException.class, () -> builder.build(1L, ForecastType.VISITOR_DAILY,
                LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 26), 14));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rejectsForecastWhenWarehouseWatermarkExceedsConfiguredLag() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ForecastProperties properties = new ForecastProperties();
        properties.setMaxWarehouseLagDays(1);
        LocalDate staleDate = LocalDate.now().minusDays(2);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), anyLong())).thenReturn(1);
        when(jdbc.query(contains("SELECT MAX(calendar_date)"), any(ResultSetExtractor.class), any(Object[].class)))
                .thenReturn(staleDate);

        ForecastFeatureBuilder builder = new ForecastFeatureBuilder(jdbc, properties);
        StaleAnalyticsDataException error = assertThrows(StaleAnalyticsDataException.class,
                () -> builder.build(1L, ForecastType.VISITOR_DAILY,
                        LocalDate.now().plusDays(1), LocalDate.now().plusDays(7), 14));
        assertEquals(staleDate, error.getDataThrough());
        assertTrue(error.getWarehouseLagDays() > properties.getMaxWarehouseLagDays());
    }

    private List<DailyFeature> rows(int count, boolean positive) {
        List<DailyFeature> rows = new ArrayList<>();
        LocalDate start = LocalDate.of(2026, 1, 1);
        for (int i = 0; i < count; i++) {
            LocalDate d = start.plusDays(i);
            rows.add(new DailyFeature(d, d.getDayOfWeek(), d.getDayOfWeek().getValue() >= 6,
                    positive ? 100 + i : 0, BigDecimal.valueOf(1000 + i * 20), 90 + i, 15, 0, 0));
        }
        return rows;
    }
}
