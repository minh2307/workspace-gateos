package com.smartpark.ai.provider;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component("aiProvider")
public class AiProviderHealthIndicator implements HealthIndicator {
    private final AiProviderRouter router;
    public AiProviderHealthIndicator(AiProviderRouter router) { this.router = router; }
    @Override public Health health() {
        return router.isConfigured() ? Health.up().withDetail("provider", router.primaryId()).build()
                : Health.down().withDetail("reason", "AI provider is not configured").build();
    }
}
