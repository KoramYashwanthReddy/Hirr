package com.hyrrapp.modules.websocket.publisher;

import com.hyrrapp.modules.websocket.config.WebSocketProperties;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class RealtimePublisher {

    private static final String USER_REALTIME_DESTINATION = "/queue/realtime";

    private final SimpMessagingTemplate messagingTemplate;
    private final WebSocketProperties webSocketProperties;

    /**
     * Publish a real-time message to a specific user's private queue.
     * The user is identified by their principal name (email).
     * This method MUST NOT be called inside a database transaction.
     */
    public void publishToUser(String userEmail, RealtimeMessage<?> message) {
        if (!webSocketProperties.isEnabled()) {
            return;
        }
        if (userEmail == null || message == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(userEmail, USER_REALTIME_DESTINATION, message);
            log.debug("Realtime message [{}] published to user [{}]",
                    message.getEventType(), maskEmail(userEmail));
        } catch (MessagingException ex) {
            log.warn("Failed to deliver realtime message [{}] to user: {}",
                    message.getEventType(), ex.getMessage());
        } catch (Exception ex) {
            log.warn("Unexpected error delivering realtime message [{}]: {}",
                    message.getEventType(), ex.getMessage());
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        int atIndex = email.indexOf('@');
        return email.substring(0, Math.min(2, atIndex)) + "***" + email.substring(atIndex);
    }
}
