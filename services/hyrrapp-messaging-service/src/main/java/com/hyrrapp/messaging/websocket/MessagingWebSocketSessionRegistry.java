package com.hyrrapp.messaging.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class MessagingWebSocketSessionRegistry {

    private final ConcurrentHashMap<String, Set<String>> userSessions = new ConcurrentHashMap<>();

    public void registerSession(String userIdentifier, String sessionId) {
        userSessions.computeIfAbsent(userIdentifier, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
        log.info("WebSocket session registered: sessionId={}, user={}", sessionId, maskIdentifier(userIdentifier));
    }

    public void removeSession(String userIdentifier, String sessionId) {
        Set<String> sessions = userSessions.get(userIdentifier);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                userSessions.remove(userIdentifier);
            }
        }
        log.info("WebSocket session removed: sessionId={}, user={}", sessionId, maskIdentifier(userIdentifier));
    }

    public Set<String> getSessionsForUser(String userIdentifier) {
        return Collections.unmodifiableSet(
                userSessions.getOrDefault(userIdentifier, ConcurrentHashMap.newKeySet()));
    }

    public boolean hasActiveSessions(String userIdentifier) {
        Set<String> sessions = userSessions.get(userIdentifier);
        return sessions != null && !sessions.isEmpty();
    }

    public int getTotalActiveConnections() {
        return userSessions.values().stream().mapToInt(Set::size).sum();
    }

    private String maskIdentifier(String id) {
        if (id == null) return "***";
        if (id.contains("@")) {
            int atIndex = id.indexOf('@');
            return id.substring(0, Math.min(2, atIndex)) + "***" + id.substring(atIndex);
        }
        return id.length() > 3 ? id.substring(0, 2) + "***" : "***";
    }
}
