package com.smartpark.domain.notification.email;

import lombok.Getter; import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import java.util.List;

@Component @ConfigurationProperties(prefix="smartpark.notification.email") @Getter @Setter
public class EmailNotificationProperties {
    private boolean enabled=true;
    private int batchSize=50;
    private long pollDelayMs=5000;
    private int maxRetry=4;
    private int processingTimeoutMinutes=10;
    private List<Long> retryDelaysSeconds=List.of(60L,300L,900L,3600L);
    private String from="no-reply@smartpark.local";
    private String fromName="SmartPark";
    private String replyTo="support@smartpark.local";
    private String frontendUrl="http://localhost:3000";
    private String payloadEncryptionKey="";
    private boolean testEnabled=false;
    private List<String> testRecipientAllowlist=List.of();
}
