package com.smartpark.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.payos.PayOS;

@Configuration
@ConfigurationProperties(prefix = "app.payos")
@Getter @Setter
public class PayOSConfig {
    private String clientId = "";
    private String apiKey = "";
    private String checksumKey = "";
    private String returnUrl = "http://localhost:3000/payment/success";
    private String cancelUrl = "http://localhost:3000/payment/cancel";

    @Bean
    PayOS payOS() {
        return new PayOS(clientId, apiKey, checksumKey);
    }
}
