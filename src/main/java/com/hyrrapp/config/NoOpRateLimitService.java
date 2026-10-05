package com.hyrrapp.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpRateLimitService implements RateLimitService {

    private static class TokenBucket {
        final AtomicInteger count = new AtomicInteger(0);
        volatile long windowStartSecond = Instant.now().getEpochSecond();

        boolean tryConsume(int maxPerMinute) {
            long currentSecond = Instant.now().getEpochSecond();
            if (currentSecond - windowStartSecond >= 60) {
                synchronized (this) {
                    if (currentSecond - windowStartSecond >= 60) {
                        count.set(0);
                        windowStartSecond = currentSecond;
                    }
                }
            }
            return count.incrementAndGet() <= maxPerMinute;
        }
    }

    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    public NoOpRateLimitService() {
        log.info("Redis is disabled (app.redis.enabled=false). Initialized NoOp/In-Memory RateLimitService fallback.");
    }

    @Override
    public boolean tryConsume(String rateType, String clientIp, int maxAllowedPerMinute) {
        String key = rateType + ":" + clientIp;
        TokenBucket bucket = buckets.computeIfAbsent(key, k -> new TokenBucket());
        return bucket.tryConsume(maxAllowedPerMinute);
    }
}
