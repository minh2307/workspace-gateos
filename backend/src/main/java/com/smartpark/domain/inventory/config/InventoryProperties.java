package com.smartpark.domain.inventory.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "smartpark.inventory")
@Getter
@Setter
public class InventoryProperties {
    private long reservationTtlMinutes = 15;
    private int expirationBatchSize = 100;
    private long expirationScanDelayMs = 30_000;
}
