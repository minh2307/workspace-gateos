package com.smartpark.ai.config;

import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.time.Duration;

/** Applies the configured local-model timeout to Spring AI's auto-configured RestClient. */
@Configuration
public class AiHttpClientConfiguration {
    @Bean
    RestClientCustomizer aiRestClientTimeoutCustomizer(AiProviderProperties properties) {
        return builder -> {
            Duration timeout = Duration.ofSeconds(properties.getRequestTimeoutSeconds());
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(timeout);
            factory.setReadTimeout(timeout);
            builder.requestFactory(factory);
        };
    }
}
