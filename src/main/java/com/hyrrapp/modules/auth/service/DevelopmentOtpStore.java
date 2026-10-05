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
    public boolean storeOtp(String email, String code, long ttlSeconds) {
        memoryCache.put(email, new OtpRecord(code, Instant.now().plusSeconds(ttlSeconds)));
        log.debug("[DEV MODE] Stored in-memory OTP for [{}]", email);
        return true;
    }

    @Override
    public Optional<String> getOtp(String email) {
        OtpRecord record = memoryCache.get(email);
        if (record == null) return Optional.empty();
        if (Instant.now().isAfter(record.expiresAt)) {
            memoryCache.remove(email);
            return Optional.empty();
        }
        return Optional.of(record.code);
    }

    @Override
    public Long incrementAttempts(String email, long ttlSeconds) {
        OtpRecord record = memoryCache.get(email);
        if (record == null) return 1L;
        record.attempts++;
        return record.attempts;
    }

    @Override
    public void removeOtp(String email) {
        memoryCache.remove(email);
    }

    @Override
    public boolean setCooldown(String email, long cooldownSeconds) {
        cooldownCache.put(email, Instant.now().plusSeconds(cooldownSeconds));
        return true;
    }

    @Override
    public boolean isCoolingDown(String email) {
        Instant expires = cooldownCache.get(email);
        if (expires == null) return false;
        if (Instant.now().isAfter(expires)) {
            cooldownCache.remove(email);
            return false;
        }
        return true;
    }
}
