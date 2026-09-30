package com.smartpark.domain.auth.service;

import com.smartpark.common.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PasswordResetRateLimiter {
    private static final DefaultRedisScript<Long> INCREMENT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return count
            """, Long.class);
    private final StringRedisTemplate redis;
    private final PasswordResetProperties properties;

    public void checkRequest(String canonicalEmail, String clientIp) {
        long seconds = properties.getRateWindowMinutes() * 60L;
        long emailCount = increment("password-reset:email:" + hash(canonicalEmail), seconds);
        long ipCount = increment("password-reset:ip:" + hash(clientIp == null ? "unknown" : clientIp), seconds);
        if (emailCount > properties.getMaxRequestsPerEmail() || ipCount > properties.getMaxRequestsPerIp()) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-RESET-RATE-LIMIT",
                    "Quá nhiều yêu cầu. Vui lòng thử lại sau.");
        }
    }

    public void checkResend(String canonicalEmail, String clientIp) {
        String emailHash = hash(canonicalEmail);
        String ipHash = hash(clientIp == null ? "unknown" : clientIp);
        long cooldown = properties.getResendCooldownSeconds();
        Boolean first = redis.opsForValue().setIfAbsent("password-reset:resend-cooldown:" + emailHash, "1", cooldown, java.util.concurrent.TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(first)) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-OTP-RESEND-COOLDOWN",
                    "Vui lòng chờ trước khi yêu cầu mã mới.");
        }
        long hour = java.util.concurrent.TimeUnit.HOURS.toSeconds(1);
        long emailCount = increment("password-reset:resend-email:" + emailHash, hour);
        long ipCount = increment("password-reset:resend-ip:" + ipHash, hour);
        if (emailCount > properties.getMaxResendsPerEmailHour() || ipCount > properties.getMaxResendsPerIpHour()) {
            throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "ERR-AUTH-OTP-RESEND-RATE-LIMIT",
                    "Quá nhiều yêu cầu. Vui lòng thử lại sau.");
        }
    }

    private long increment(String key, long seconds) {
        Long result = redis.execute(INCREMENT, List.of(key), String.valueOf(seconds));
        return result == null ? 1 : result;
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
