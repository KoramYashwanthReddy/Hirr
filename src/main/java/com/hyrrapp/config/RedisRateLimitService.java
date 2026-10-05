package com.hyrrapp.config;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisRateLimitService implements RateLimitService {

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;

    @Override
    public boolean tryConsume(String rateType, String clientIp, int maxAllowedPerMinute) {
        String redisRateKey = redisKeyService.getRateLimitKey(rateType, clientIp);
        Long currentCount = cacheService.increment(redisRateKey, 1, 60);

        if (currentCount != null) {
            return currentCount <= maxAllowedPerMinute;
        }
        return true;
    }
}
