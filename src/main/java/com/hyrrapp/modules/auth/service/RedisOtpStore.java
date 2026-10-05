package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisOtpStore implements OtpStore {

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;

    @Override
    public boolean storeOtp(String email, String code, long ttlSeconds) {
        String otpKey = redisKeyService.getOtpKey(email);
        String attemptsKey = redisKeyService.getOtpAttemptsKey(email);
        cacheService.delete(attemptsKey);
        return cacheService.setString(otpKey, code, ttlSeconds);
    }

    @Override
    public Optional<String> getOtp(String email) {
        String otpKey = redisKeyService.getOtpKey(email);
        return cacheService.getString(otpKey);
    }

    @Override
    public Long incrementAttempts(String email, long ttlSeconds) {
        String attemptsKey = redisKeyService.getOtpAttemptsKey(email);
        return cacheService.increment(attemptsKey, 1, ttlSeconds);
    }

    @Override
    public void removeOtp(String email) {
        String otpKey = redisKeyService.getOtpKey(email);
        String attemptsKey = redisKeyService.getOtpAttemptsKey(email);
        cacheService.delete(otpKey);
        cacheService.delete(attemptsKey);
    }

    @Override
    public boolean setCooldown(String email, long cooldownSeconds) {
        String cooldownKey = redisKeyService.getOtpCooldownKey(email);
        return cacheService.setString(cooldownKey, "1", cooldownSeconds);
    }

    @Override
    public boolean isCoolingDown(String email) {
        String cooldownKey = redisKeyService.getOtpCooldownKey(email);
        return cacheService.hasKey(cooldownKey);
    }
}
