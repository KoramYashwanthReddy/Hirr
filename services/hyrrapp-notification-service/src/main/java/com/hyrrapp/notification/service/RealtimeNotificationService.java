package com.hyrrapp.notification.service;

import com.hyrrapp.notification.dto.NotificationResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimeNotificationService {

    private final ObjectProvider<SimpMessagingTemplate> messagingTemplateProvider;

    public void sendRealtimeNotification(Long userId, NotificationResponse notification) {
        if (userId == null || notification == null) {
            return;
        }

        try {
            SimpMessagingTemplate template = messagingTemplateProvider.getIfAvailable();
            if (template != null) {
                // Broadcast to user-specific queue and topic
                template.convertAndSend("/topic/notifications/" + userId, notification);
                template.convertAndSendToUser(String.valueOf(userId), "/queue/notifications", notification);
                log.debug("Real-time notification dispatched to user ID {}", userId);
            }
        } catch (Exception ex) {
            log.warn("Failed to deliver real-time WebSocket notification for user {}: {}", userId, ex.getMessage());
        }
    }

    public void sendUnreadCountUpdate(Long userId, long unreadCount) {
        if (userId == null) {
            return;
        }

        try {
            SimpMessagingTemplate template = messagingTemplateProvider.getIfAvailable();
            if (template != null) {
                Map<String, Object> payload = Map.of("unreadCount", unreadCount, "userId", userId);
                template.convertAndSend("/topic/notifications/" + userId + "/unread-count", (Object) payload);
                template.convertAndSendToUser(String.valueOf(userId), "/queue/unread-count", (Object) payload);
            }
        } catch (Exception ex) {
            log.warn("Failed to deliver real-time unread count update for user {}: {}", userId, ex.getMessage());
        }
    }
}
