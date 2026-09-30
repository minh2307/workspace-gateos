package com.smartpark.domain.auth.service;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "smartpark.password-reset")
@Getter
@Setter
public class PasswordResetProperties {
    private int otpTtlMinutes = 10;
    private int resetSessionTtlMinutes = 10;
    private int maxRequestsPerEmail = 3;
    private int maxRequestsPerIp = 10;
    private int rateWindowMinutes = 15;
    private int resendCooldownSeconds = 60;
    private int maxResendsPerEmailHour = 5;
    private int maxResendsPerIpHour = 10;
    private int maxOtpAttempts = 5;
    private long minimumResponseMillis = 200;
}
