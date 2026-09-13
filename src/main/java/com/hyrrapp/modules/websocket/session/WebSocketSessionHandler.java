package com.hyrrapp.modules.websocket.session;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebSocketSessionHandler {

    private final WebSocketSessionRegistry sessionRegistry;

    @EventListener
    public void onSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        Principal user = event.getUser();
        if (user != null && sessionId != null) {
            sessionRegistry.registerSession(user.getName(), sessionId);
            log.info("WebSocket session connected: sessionId={}", sessionId);
        }
    }

    @EventListener
    public void onSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        Principal user = event.getUser();
        if (user != null && sessionId != null) {
            sessionRegistry.removeSession(user.getName(), sessionId);
            log.info("WebSocket session disconnected: sessionId={}", sessionId);
        }
    }
}
