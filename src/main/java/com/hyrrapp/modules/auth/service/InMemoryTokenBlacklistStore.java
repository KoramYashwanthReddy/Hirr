package com.hyrrapp.modules.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory fallback token & session blacklist store with strict capacity bounds (50,000 max)
 * and automatic TTL eviction to eliminate heap memory leaks when Redis is disabled.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryTokenBlacklistStore implements TokenBlacklistStore {

    public static final int MAX_ENTRIES = 50_000;
    public static final long DEFAULT_SESSION_REVOCATION_TTL_MS = 24 * 60 * 60 * 1000L; // 24 hours

    private final Map<String, Long> blacklistedTokensFallback = new ConcurrentHashMap<>();
    // userKey -> (sessionId -> expiryMs)
    private final Map<String, Map<String, Long>> revokedUserSessionsFallback = new ConcurrentHashMap<>();

    public InMemoryTokenBlacklistStore() {
        log.info("Redis is disabled (app.redis.enabled=false). Initialized bounded InMemoryTokenBlacklistStore with automatic TTL eviction.");
    }

    @Override
    public void blacklistToken(String token, long durationMs) {
        if (token == null || token.isBlank()) return;
        cleanupExpiredTokens();

        if (blacklistedTokensFallback.size() >= MAX_ENTRIES) {
            var it = blacklistedTokensFallback.keySet().iterator();
            if (it.hasNext()) blacklistedTokensFallback.remove(it.next());
        }

        long expiry = System.currentTimeMillis() + durationMs;
        blacklistedTokensFallback.put(tokenKey(token), expiry);
    }

    @Override
    public boolean isTokenBlacklisted(String token) {
        if (token == null || token.isBlank()) return false;
        String cleanToken = tokenKey(token);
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
        cleanupExpiredTokens();

        if (revokedUserSessionsFallback.size() >= MAX_ENTRIES) {
            var it = revokedUserSessionsFallback.keySet().iterator();
            if (it.hasNext()) revokedUserSessionsFallback.remove(it.next());
        }

        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        long expiry = System.currentTimeMillis() + DEFAULT_SESSION_REVOCATION_TTL_MS;
        revokedUserSessionsFallback.computeIfAbsent(userKey, k -> new ConcurrentHashMap<>()).put(sessionId, expiry);
    }

    @Override
    public boolean isSessionRevoked(String username, String sessionId) {
        if (username == null || sessionId == null) return false;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        Map<String, Long> sessions = revokedUserSessionsFallback.get(userKey);
        if (sessions == null) return false;
        Long expiry = sessions.get(sessionId);
        if (expiry == null) return false;
        if (System.currentTimeMillis() > expiry) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                revokedUserSessionsFallback.remove(userKey);
            }
            return false;
        }
        return true;
    }

    @Override
    public void unrevokeSession(String username, String sessionId) {
        if (username == null || sessionId == null) return;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        Map<String, Long> sessions = revokedUserSessionsFallback.get(userKey);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                revokedUserSessionsFallback.remove(userKey);
            }
        }
    }

    @Override
    public void clearRevocationsForUser(String username) {
        if (username == null) return;
        String userKey = username.trim().toLowerCase(java.util.Locale.ROOT);
        revokedUserSessionsFallback.remove(userKey);
    }

    @Scheduled(fixedDelay = 60000)
    public void cleanupExpiredTokens() {
        long now = System.currentTimeMillis();
        int initialTokens = blacklistedTokensFallback.size();
        blacklistedTokensFallback.entrySet().removeIf(entry -> entry.getValue() < now);

        revokedUserSessionsFallback.entrySet().removeIf(entry -> {
            entry.getValue().entrySet().removeIf(s -> s.getValue() < now);
            return entry.getValue().isEmpty();
        });

        int purgedTokens = initialTokens - blacklistedTokensFallback.size();
        if (purgedTokens > 0) {
            log.debug("Cleaned up {} expired blacklisted tokens", purgedTokens);
        }
    }

    public int getBlacklistedTokenCount() {
        return blacklistedTokensFallback.size();
    }

    public int getRevokedUserSessionCount() {
        return revokedUserSessionsFallback.size();
    }

    private String tokenKey(String token) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(token.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
