package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisTwoFactorChallengeStore implements TwoFactorChallengeStore {

    private final org.springframework.data.redis.core.StringRedisTemplate redis;
    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;

    @Override
    public boolean store(String tempToken, Long userId, long credentialVersion, long ttlSeconds) {
        return cacheService.setString(key(tempToken), userId + ":" + credentialVersion, ttlSeconds);
    }

    @Override
    public Optional<Challenge> find(String tempToken) {
        return cacheService.getString(key(tempToken)).flatMap(value -> {
            try {
                String[] fields = value.split(":", -1);
                if (fields.length != 2) return Optional.empty();
                return Optional.of(new Challenge(Long.parseLong(fields[0]), Long.parseLong(fields[1])));
            } catch (NumberFormatException invalidValue) {
                return Optional.empty();
            }
        });
    }

    @Override
    public Optional<Challenge> consume(String tempToken) {
        String value = redis.opsForValue().getAndDelete(key(tempToken));
        if (value == null) return Optional.empty();
        try {
            String[] fields = value.split(":", -1);
            if (fields.length != 2) return Optional.empty();
            return Optional.of(new Challenge(Long.parseLong(fields[0]), Long.parseLong(fields[1])));
        } catch (NumberFormatException invalidValue) {
            return Optional.empty();
        }
    }

    @Override
    public void remove(String tempToken) {
        if (redis.opsForValue().getAndDelete(key(tempToken)) == null) {
            throw new org.springframework.security.authentication.CredentialsExpiredException("Sign in again.");
        }
    }

    private String key(String tempToken) {
        return redisKeyService.getTwoFactorChallengeKey(tempToken);
    }
}
