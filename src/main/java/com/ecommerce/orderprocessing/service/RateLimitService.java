package com.ecommerce.orderprocessing.service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {

    private final StringRedisTemplate stringRedisTemplate;
    private final long maxRequests;
    private final Duration window;

    public RateLimitService(
            StringRedisTemplate stringRedisTemplate,
            @Value("${app.rate-limit.max-requests:3}") long maxRequests,
            @Value("${app.rate-limit.window-seconds:60}") long windowSeconds
    ) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.maxRequests = maxRequests;
        this.window = Duration.ofSeconds(windowSeconds);
    }

    public RateLimitResult checkLimit(String clientId) {
        String key = "rate_limit:" + clientId;

        Long requestCount = stringRedisTemplate.opsForValue().increment(key);
        if (requestCount == null) {
            return new RateLimitResult(true, maxRequests, window.getSeconds(), 0);
        }

        if (requestCount == 1L) {
            stringRedisTemplate.expire(key, window);
        }

        Long ttlSeconds = stringRedisTemplate.getExpire(key);
        long retryAfterSeconds = ttlSeconds != null && ttlSeconds > 0 ? ttlSeconds : window.getSeconds();

        return new RateLimitResult(requestCount <= maxRequests, maxRequests, window.getSeconds(), retryAfterSeconds);
    }

    public record RateLimitResult(
            boolean allowed,
            long maxRequests,
            long windowSeconds,
            long retryAfterSeconds
    ) {
    }
}
