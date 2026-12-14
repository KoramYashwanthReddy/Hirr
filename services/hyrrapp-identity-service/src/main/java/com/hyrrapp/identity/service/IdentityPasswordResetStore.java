package com.hyrrapp.identity.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;

@Service
@RequiredArgsConstructor
public class IdentityPasswordResetStore {
    private static final String PREFIX = "hirr:auth:pwd_reset:";
    private final StringRedisTemplate redis;

    public boolean issue(long userId, long credentialVersion, String tokenHash) {
        try {
            Boolean fresh = redis.opsForValue().setIfAbsent(PREFIX + "cooldown:" + userId, "1", Duration.ofSeconds(60));
            if (!Boolean.TRUE.equals(fresh)) return false;
            redis.opsForValue().set(PREFIX + tokenHash, userId + ":" + credentialVersion, Duration.ofMinutes(15));
            return true;
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Password reset storage is unavailable");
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
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Password reset storage is unavailable");
        }
    }

    public void invalidate(String tokenHash) {
        try { redis.delete(PREFIX + tokenHash); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Password reset storage is unavailable"); }
    }

    public record Credential(long userId, long credentialVersion) {}
}
