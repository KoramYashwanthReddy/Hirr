package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.exception.ServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class RedisPasswordResetStore {
    private static final String PREFIX = "hirr:auth:pwd_reset:";
    private static final Duration TTL = Duration.ofMinutes(15);
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private final StringRedisTemplate redis;

    public boolean issue(long userId, long credentialVersion, String tokenHash) {
        try {
            Boolean first = redis.opsForValue().setIfAbsent(PREFIX + "cooldown:" + userId, "1", COOLDOWN);
            if (!Boolean.TRUE.equals(first)) return false;
            redis.opsForValue().set(PREFIX + tokenHash, userId + ":" + credentialVersion, TTL);
            return true;
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("Password reset storage is unavailable", ex);
        }
    }

    public Credential consume(String tokenHash) {
        try {
            String value = redis.opsForValue().getAndDelete(PREFIX + tokenHash);
            if (value == null) return null;
            String[] parts = value.split(":", 2);
            if (parts.length != 2) return null;
            return new Credential(Long.parseLong(parts[0]), Long.parseLong(parts[1]));
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("Password reset storage is unavailable", ex);
        }
    }

    public void invalidate(String tokenHash) {
        try { redis.delete(PREFIX + tokenHash); }
        catch (RuntimeException ex) { throw new ServiceUnavailableException("Password reset storage is unavailable", ex); }
    }

    public record Credential(long userId, long credentialVersion) {}
}
