package com.smartpark.event.outbox;
import lombok.Getter; import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
@Configuration @ConfigurationProperties("smartpark.outbox") @Getter @Setter
public class OutboxProperties { private boolean enabled=true; private int batchSize=50; private long pollDelayMs=1000; private int maxRetry=8; private long initialBackoffMs=1000; private long publishTimeoutSeconds=10; }
