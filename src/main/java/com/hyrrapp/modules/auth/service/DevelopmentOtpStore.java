package com.hyrrapp.modules.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class DevelopmentOtpStore implements OtpStore {

    private static class OtpRecord {
        final String code;
        final Instant expiresAt;
        long attempts;

        OtpRecord(String code, Instant expiresAt) {
            this.code = code;
            this.expiresAt = expiresAt;
            this.attempts = 0;
        }
    }

    private final Map<String, OtpRecord> memoryCache = new ConcurrentHashMap<>();
    private final Map<String, Instant> cooldownCache = new ConcurrentHashMap<>();

    public DevelopmentOtpStore() {
        log.info("Redis is disabled (app.redis.enabled=false). Initialized Development/In-Memory OTP Store (DEVELOPMENT ONLY).");
    }

    @Override
    public boolean storeOtp(OtpPurpose purpose, String email, String code, long ttlSeconds) {
        memoryCache.put(key(purpose, email), new OtpRecord(code, Instant.now().plusSeconds(ttlSeconds)));
        log.debug("[DEV MODE] Stored in-memory OTP.");
        return true;
    }

    @Override
    public Optional<String> getOtp(OtpPurpose purpose, String email) {
        OtpRecord record = memoryCache.get(key(purpose, email));
        if (record == null) return Optional.empty();
        if (Instant.now().isAfter(record.expiresAt)) {
            memoryCache.remove(key(purpose, email));
            return Optional.empty();
        }
        return Optional.of(record.code);
    }

    @Override
    public Long incrementAttempts(OtpPurpose purpose, String email, long ttlSeconds) {
        OtpRecord record = memoryCache.get(key(purpose, email));
        if (record == null) return 1L;
        record.attempts++;
        return record.attempts;
    }

    @Override
    public long verifyAndConsumeOtp(OtpPurpose purpose, String email, String submittedCode, long ttlSeconds, int maxAttempts) {
        String key = key(purpose, email);
        OtpRecord record = memoryCache.get(key);
        if (record == null) return -1L;

        synchronized (record) {
            if (memoryCache.get(key) != record || Instant.now().isAfter(record.expiresAt)) {
                memoryCache.remove(key, record);
                return -1L;
            }
            if (++record.attempts > maxAttempts) {
                memoryCache.remove(key, record);
                return -2L;
            }
            if (!record.code.equals(submittedCode)) return 0L;
            memoryCache.remove(key, record);
            return 1L;
        }
    }

    @Override
    public void removeOtp(OtpPurpose purpose, String email) {
        memoryCache.remove(key(purpose, email));
    }

    @Override
    public boolean setCooldown(OtpPurpose purpose, String email, long cooldownSeconds) {
        java.util.concurrent.atomic.AtomicBoolean acquired = new java.util.concurrent.atomic.AtomicBoolean(false);
        Instant now = Instant.now();
        String cacheKey = key(purpose, email);
        cooldownCache.compute(cacheKey, (ignored, expiresAt) -> {
            if (expiresAt == null || !now.isBefore(expiresAt)) {
                acquired.set(true);
                return now.plusSeconds(cooldownSeconds);
            }
            return expiresAt;
        });
        return acquired.get();
    }

    @Override
    public boolean isCoolingDown(OtpPurpose purpose, String email) {
        String cacheKey = key(purpose, email);
        Instant expires = cooldownCache.get(cacheKey);
        if (expires == null) return false;
        if (Instant.now().isAfter(expires)) {
            cooldownCache.remove(cacheKey);
            return false;
        }
        return true;
    }

    @Override
    public void clearCooldown(OtpPurpose purpose, String email) {
        cooldownCache.remove(key(purpose, email));
    }

    private String key(OtpPurpose purpose, String email) {
        return purpose.name() + ":" + email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
