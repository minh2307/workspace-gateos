package com.smartpark.domain.chat.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.chat.config.ChatProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component @RequiredArgsConstructor
public class ChatRateLimiter {
    private final StringRedisTemplate redis;
    private final ChatProperties properties;
    private final ConcurrentHashMap<String, LocalCounter> local = new ConcurrentHashMap<>();

    public void check(Long userId, boolean admin) {
        int limit = admin ? properties.getAdminRequestsPerMinute() : properties.getCustomerRequestsPerMinute();
        long minute = Instant.now().getEpochSecond() / 60;
        String key = "chat:rate:" + userId + ":" + minute;
        long count;
        try {
            Long redisCount = redis.opsForValue().increment(key);
            if (redisCount == null) throw new IllegalStateException("Redis increment returned null");
            if (redisCount == 1) redis.expire(key, Duration.ofMinutes(2));
            count = redisCount;
        } catch (Exception ignored) {
            LocalCounter counter = local.compute(key, (k, old) -> old == null || old.minute != minute
                    ? new LocalCounter(minute, new AtomicInteger(1)) : increment(old));
            count = counter.count.get();
            if (local.size() > 10000) local.entrySet().removeIf(e -> e.getValue().minute < minute - 2);
        }
        if (count > limit) throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "CHAT_RATE_LIMITED",
                "Bạn đã vượt quá giới hạn chat mỗi phút. Vui lòng thử lại sau.");
    }
    private LocalCounter increment(LocalCounter value) { value.count.incrementAndGet(); return value; }
    private record LocalCounter(long minute, AtomicInteger count) { }
}
