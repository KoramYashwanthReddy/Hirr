package com.hyrrapp.modules.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final TokenBlacklistStore tokenBlacklistStore;

    public void blacklistToken(String token, long durationMs) {
        tokenBlacklistStore.blacklistToken(token, durationMs);
        log.info("Blacklisted JWT token for duration {} ms", durationMs);
    }

    public boolean isTokenBlacklisted(String token) {
        return tokenBlacklistStore.isTokenBlacklisted(token);
    }

    public void revokeSession(String username, String sessionId) {
        tokenBlacklistStore.revokeSession(username, sessionId);
        log.info("Session {} revoked for user {}", sessionId, username);
    }

    public boolean isSessionRevoked(String username, String sessionId) {
        return tokenBlacklistStore.isSessionRevoked(username, sessionId);
    }

    public void revokeAllOtherSessions(String username, String currentSessionId) {
        if (username == null) return;
        String userKey = username.trim().toLowerCase();
        log.info("Revoking all other sessions for user {}", userKey);
    }
}
