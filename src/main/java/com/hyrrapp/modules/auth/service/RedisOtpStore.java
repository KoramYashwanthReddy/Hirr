package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisOtpStore implements OtpStore {

    private static final RedisScript<Long> VERIFY_AND_CONSUME_SCRIPT = new DefaultRedisScript<>(
            "local otp = redis.call('GET', KEYS[1])\n" +
            "if not otp then return -1 end\n" +
            "local attempts = redis.call('INCR', KEYS[2])\n" +
            "if attempts == 1 or redis.call('TTL', KEYS[2]) == -1 then redis.call('EXPIRE', KEYS[2], ARGV[2]) end\n" +
            "if attempts > tonumber(ARGV[3]) then redis.call('DEL', KEYS[1]); return -2 end\n" +
            "if otp ~= ARGV[1] then return 0 end\n" +
            "redis.call('DEL', KEYS[1]); redis.call('DEL', KEYS[2]); return 1",
            Long.class);

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean storeOtp(OtpPurpose purpose, String email, String code, long ttlSeconds) {
        String otpKey = redisKeyService.getOtpKey(purpose, email);
        String attemptsKey = redisKeyService.getOtpAttemptsKey(purpose, email);
        cacheService.delete(attemptsKey);
        return cacheService.setString(otpKey, code, ttlSeconds);
    }

    @Override
    public Optional<String> getOtp(OtpPurpose purpose, String email) {
        String otpKey = redisKeyService.getOtpKey(purpose, email);
        return cacheService.getString(otpKey);
    }

    @Override
    public Long incrementAttempts(OtpPurpose purpose, String email, long ttlSeconds) {
        String attemptsKey = redisKeyService.getOtpAttemptsKey(purpose, email);
        return cacheService.increment(attemptsKey, 1, ttlSeconds);
    }

    @Override
    public long verifyAndConsumeOtp(OtpPurpose purpose, String email, String submittedCode, long ttlSeconds, int maxAttempts) {
        Long result = stringRedisTemplate.execute(
                VERIFY_AND_CONSUME_SCRIPT,
                List.of(redisKeyService.getOtpKey(purpose, email), redisKeyService.getOtpAttemptsKey(purpose, email)),
                submittedCode,
                String.valueOf(ttlSeconds),
                String.valueOf(maxAttempts));
        return result != null ? result : -1L;
    }

    @Override
    public void removeOtp(OtpPurpose purpose, String email) {
        String otpKey = redisKeyService.getOtpKey(purpose, email);
        String attemptsKey = redisKeyService.getOtpAttemptsKey(purpose, email);
        cacheService.delete(otpKey);
        cacheService.delete(attemptsKey);
    }

    @Override
    public boolean setCooldown(OtpPurpose purpose, String email, long cooldownSeconds) {
        String cooldownKey = redisKeyService.getOtpCooldownKey(purpose, email);
        return Boolean.TRUE.equals(stringRedisTemplate.opsForValue()
                .setIfAbsent(cooldownKey, "1", Duration.ofSeconds(cooldownSeconds)));
    }

    @Override
    public boolean isCoolingDown(OtpPurpose purpose, String email) {
        String cooldownKey = redisKeyService.getOtpCooldownKey(purpose, email);
        return cacheService.hasKey(cooldownKey);
    }

    @Override
    public void clearCooldown(OtpPurpose purpose, String email) {
        cacheService.delete(redisKeyService.getOtpCooldownKey(purpose, email));
    }
}
