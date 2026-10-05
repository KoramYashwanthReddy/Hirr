package com.hyrrapp.modules.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryTokenBlacklistStore implements TokenBlacklistStore {

    private final Map<String, Long> blacklistedTokensFallback = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> revokedUserSessionsFallback = new ConcurrentHashMap<>();

    public InMemoryTokenBlacklistStore() {
        log.info("Redis is disabled (app.redis.enabled=false). Initialized InMemoryTokenBlacklistStore.");
    }

    @Override
    public void blacklistToken(String token, long durationMs) {
        if (token == null || token.isBlank()) return;
        long expiry = System.currentTimeMillis() + durationMs;
        blacklistedTokensFallback.put(token.trim(), expiry);
        cleanupExpiredTokens();
    }

    @Override
    public boolean isTokenBlacklisted(String token) {
        if (token == null || token.isBlank()) return false;
        String cleanToken = token.trim();
        Long expiry = blacklistedTokensFallback.get(cleanToken);
        if (expiry == null) return false;
        if (System.currentTimeMillis() > expiry) {
            blacklistedTokensFallback.remove(cleanToken);
            return false;
        }
        return true;
    }

    @Override
    public void revokeSession(String username, String sessionId) {
        if (username == null || sessionId == null) return;
        String userKey = username.trim().toLowerCase();
        revokedUserSessionsFallback.computeIfAbsent(userKey, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
    }

    @Override
    public boolean isSessionRevoked(String username, String sessionId) {
        if (username == null || sessionId == null) return false;
        String userKey = username.trim().toLowerCase();
        Set<String> revoked = revokedUserSessionsFallback.get(userKey);
        return revoked != null && revoked.contains(sessionId);
    }

    private void cleanupExpiredTokens() {
        long now = System.currentTimeMillis();
        blacklistedTokensFallback.entrySet().removeIf(entry -> entry.getValue() < now);
    }
}
