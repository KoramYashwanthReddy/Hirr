package com.hyrrapp.modules.auth.service;

public interface TokenBlacklistStore {

    void blacklistToken(String token, long durationMs);

    boolean isTokenBlacklisted(String token);

    void revokeSession(String username, String sessionId);

    boolean isSessionRevoked(String username, String sessionId);

    void unrevokeSession(String username, String sessionId);

    void clearRevocationsForUser(String username);
}
