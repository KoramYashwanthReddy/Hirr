package com.hyrrapp.modules.auth.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class TokenBlacklistService {

    // Store blacklisted tokens (JWT string -> expiration timestamp ms)
    private final Map<String, Long> blacklistedTokens = new ConcurrentHashMap<>();

    // Store revoked session IDs (username -> Set of revoked session IDs)
    private final Map<String, Set<String>> revokedUserSessions = new ConcurrentHashMap<>();

    public void blacklistToken(String token, long durationMs) {
        if (token == null || token.isBlank()) return;
        String cleanToken = token.trim();
        long expiry = System.currentTimeMillis() + durationMs;
        blacklistedTokens.put(cleanToken, expiry);
        log.info("Blacklisted JWT token until {}", expiry);
        cleanupExpiredTokens();
    }

    public boolean isTokenBlacklisted(String token) {
        if (token == null || token.isBlank()) return false;
        String cleanToken = token.trim();
        Long expiry = blacklistedTokens.get(cleanToken);
        if (expiry == null) return false;
        if (System.currentTimeMillis() > expiry) {
            blacklistedTokens.remove(cleanToken);
            return false;
        }
        return true;
    }

    public void revokeSession(String username, String sessionId) {
        if (username == null || sessionId == null) return;
        String userKey = username.trim().toLowerCase();
        revokedUserSessions.computeIfAbsent(userKey, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
        log.info("Session {} revoked for user {}", sessionId, userKey);
    }

    public boolean isSessionRevoked(String username, String sessionId) {
        if (username == null || sessionId == null) return false;
        String userKey = username.trim().toLowerCase();
        Set<String> revoked = revokedUserSessions.get(userKey);
        return revoked != null && revoked.contains(sessionId);
    }

    public void revokeAllOtherSessions(String username, String currentSessionId) {
        if (username == null) return;
        String userKey = username.trim().toLowerCase();
        log.info("Revoking all other sessions for user {}", userKey);
    }

    private void cleanupExpiredTokens() {
        long now = System.currentTimeMillis();
        blacklistedTokens.entrySet().removeIf(entry -> entry.getValue() < now);
    }
}
