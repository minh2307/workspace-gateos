package com.smartpark.domain.forecast.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties("smartpark.forecast")
public class ForecastProperties {
    private boolean enabled = true;
    private int maxHorizonDays = 30;
    private int minHistoryDays = 14;
    private int maxHistoryDays = 365;
    private int maxWarehouseLagDays = 30;
    private int maxRequestsPerUserHour = 10;
    private int cacheHours = 24;
    private int processingTimeoutMinutes = 10;
    private long workerPollDelayMs = 1000;
    private int workerBatchSize = 5;
    private Gemini gemini = new Gemini();

    @Getter
    @Setter
    public static class Gemini {
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        private String apiKey = "";
        private String model = "";
        private int connectTimeoutSeconds = 10;
        private int readTimeoutSeconds = 30;
        private int maxRetry = 2;
        private int dailyRequestLimit = 100;
    }
}
