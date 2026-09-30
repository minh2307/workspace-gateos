package com.smartpark.domain.forecast.model;

public final class ForecastEnums {
    private ForecastEnums() {}

    public enum ForecastType {
        VISITOR_DAILY, REVENUE_DAILY, TICKET_DEMAND, PEAK_HOUR, PARK_LOAD,
        STAFFING_RECOMMENDATION, INCIDENT_RISK, MAINTENANCE_DEMAND
    }

    public enum RequestStatus {
        PENDING, PROCESSING, COMPLETED, FAILED, INSUFFICIENT_DATA, STALE_ANALYTICS_DATA, FALLBACK_COMPLETED
    }

    public enum ForecastSource { GEMINI, STATISTICAL_FALLBACK }
}
