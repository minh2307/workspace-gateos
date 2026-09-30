package com.smartpark.domain.forecast.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties("smartpark.analytics.datasource")
public class AnalyticsDataSourceProperties {
    private String url;
    private String username;
    private String password;
    private int maximumPoolSize = 5;
}
