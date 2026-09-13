package com.hyrrapp.modules.websocket.session;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory registry tracking active WebSocket session IDs per user.
 * NOTE: Single-instance only. Not suitable for multi-node deployment without a shared store.
 */
@Component
@Slf4j
public class WebSocketSessionRegistry {

    private final ConcurrentHashMap<String, Set<String>> userSessions = new ConcurrentHashMap<>();

    public void registerSession(String userEmail, String sessionId) {
        userSessions.computeIfAbsent(userEmail, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
        log.info("WebSocket session registered: sessionId={}, user={}", sessionId, maskEmail(userEmail));
    }

    public void removeSession(String userEmail, String sessionId) {
        Set<String> sessions = userSessions.get(userEmail);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                userSessions.remove(userEmail);
            }
        }
        log.info("WebSocket session removed: sessionId={}, user={}", sessionId, maskEmail(userEmail));
    }

    public Set<String> getSessionsForUser(String userEmail) {
        return Collections.unmodifiableSet(
                userSessions.getOrDefault(userEmail, ConcurrentHashMap.newKeySet()));
    }

    public boolean hasActiveSessions(String userEmail) {
        Set<String> sessions = userSessions.get(userEmail);
        return sessions != null && !sessions.isEmpty();
    }

    public int getTotalActiveConnections() {
        return userSessions.values().stream().mapToInt(Set::size).sum();
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int atIndex = email.indexOf('@');
        return email.substring(0, Math.min(2, atIndex)) + "***" + email.substring(atIndex);
    }
}
