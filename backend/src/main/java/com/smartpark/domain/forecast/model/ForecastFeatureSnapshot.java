package com.smartpark.domain.forecast.model;

import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record ForecastFeatureSnapshot(
        Long parkId,
        ForecastType forecastType,
        LocalDate historyFrom,
        LocalDate historyTo,
        LocalDate forecastFrom,
        LocalDate forecastTo,
        List<DailyFeature> daily,
        Summary summary,
        LocalDate dataThrough,
        long warehouseLagDays,
        int qualifyingDayCount
) {
    public ForecastFeatureSnapshot(Long parkId, ForecastType forecastType, LocalDate historyFrom, LocalDate historyTo,
                                   LocalDate forecastFrom, LocalDate forecastTo, List<DailyFeature> daily, Summary summary) {
        this(parkId, forecastType, historyFrom, historyTo, forecastFrom, forecastTo, daily, summary, historyTo, 0, 0);
    }
    public record DailyFeature(LocalDate date, DayOfWeek dayOfWeek, boolean weekend,
                               long visitors, BigDecimal revenue, long ticketsSold,
                               Integer peakHour, long incidents, long maintenance) {}

    public record Summary(double averageVisitors, double averageRevenue, double averageTickets,
                          double weekdayAverage, double weekendAverage, double rolling7Average,
                          double trendPercent, double volatility, Integer dominantPeakHour,
                          Map<String, Double> weekdaySeasonality) {}
}
