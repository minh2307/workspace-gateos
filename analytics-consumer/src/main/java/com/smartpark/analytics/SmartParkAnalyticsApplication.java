package com.smartpark.analytics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class SmartParkAnalyticsApplication {
    public static void main(String[] args) {
        SpringApplication.run(SmartParkAnalyticsApplication.class, args);
    }
}
