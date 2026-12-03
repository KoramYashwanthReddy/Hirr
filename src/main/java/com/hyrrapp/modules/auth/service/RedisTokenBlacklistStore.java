package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisTokenBlacklistStore implements TokenBlacklistStore {

    private final CacheService cacheService;
    private final RedisKeyService redisKeyService;

    @Override
    public void blacklistToken(String token, long durationMs) {
        if (token == null || token.isBlank()) return;
        String cleanToken = token.trim();
        long ttlSeconds = Math.max(1, durationMs / 1000);
        String redisKey = redisKeyService.getJwtBlacklistKey(cleanToken);
        if (!cacheService.setString(redisKey, "blacklisted", ttlSeconds)) {
            throw new IllegalStateException("Token revocation could not be persisted");
        }
    }

    @Override
    public boolean isTokenBlacklisted(String token) {
        if (token == null || token.isBlank()) return false;
        String cleanToken = token.trim();
        String redisKey = redisKeyService.getJwtBlacklistKey(cleanToken);
        return cacheService.hasKey(redisKey);
    }

    @Override
    public void revokeSession(String username, String sessionId) {
        if (username == null || sessionId == null) return;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        String redisKey = redisKeyService.getUserSessionRevokedKey(userKey + ":" + sessionId);
        if (!cacheService.setString(redisKey, "revoked", 86400)) {
            throw new IllegalStateException("Session revocation could not be persisted");
        }
    }

    @Override
    public boolean isSessionRevoked(String username, String sessionId) {
        if (username == null || sessionId == null) return false;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        String redisKey = redisKeyService.getUserSessionRevokedKey(userKey + ":" + sessionId);
        return cacheService.hasKey(redisKey);
    }

    @Override
    public void unrevokeSession(String username, String sessionId) {
        if (username == null || sessionId == null) return;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        String redisKey = redisKeyService.getUserSessionRevokedKey(userKey + ":" + sessionId);
        cacheService.delete(redisKey);
    }

    @Override
    public void clearRevocationsForUser(String username) {
        if (username == null) return;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        // Clear any specific session if present
    }
}
