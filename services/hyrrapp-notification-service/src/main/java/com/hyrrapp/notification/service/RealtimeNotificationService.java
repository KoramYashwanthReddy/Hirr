package com.hyrrapp.notification.service;

import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.RealtimeEvent;
import com.hyrrapp.notification.entity.Notification;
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
    private final SseConnectionRegistry sseConnectionRegistry;
    private final ObjectProvider<BrowserPushNotificationService> pushNotificationServiceProvider;

    public void sendRealtimeNotification(Long userId, NotificationResponse notification) {
        if (userId == null || notification == null) {
            return;
        }

        Long tenantId = notification.getTenantId();
        Long notifId = notification.getId();

        // 1. Dispatch via Server-Sent Events (SSE)
        try {
            RealtimeEvent event = RealtimeEvent.notificationCreated(
                    notifId,
                    null, // unread count can be refreshed by consumer or sent separately
                    tenantId,
                    notification.getCorrelationId()
            );
            int sseDelivered = sseConnectionRegistry.sendEventToUser(userId, event);
            log.debug("Dispatched SSE notification.created for notif {} to user {} (active streams: {})",
                    notifId, userId, sseDelivered);
        } catch (Exception ex) {
            log.warn("Failed to deliver SSE notification for user {}: {}", userId, ex.getMessage());
        }

        // 2. Dispatch via Browser Push (if applicable)
        try {
            BrowserPushNotificationService pushService = pushNotificationServiceProvider.getIfAvailable();
            if (pushService != null && pushService.isPushEnabled()) {
                Notification domainNotif = Notification.builder()
                        .id(notification.getId())
                        .userId(userId)
                        .tenantId(tenantId)
                        .type(notification.getType())
                        .title(notification.getTitle())
                        .build();
                pushService.dispatchPushNotification(userId, tenantId, domainNotif);
            }
        } catch (Exception ex) {
            log.warn("Failed to dispatch push notification for user {}: {}", userId, ex.getMessage());
        }

        // 3. Fallback / legacy WebSocket STOMP broadcast
        try {
            SimpMessagingTemplate template = messagingTemplateProvider.getIfAvailable();
            if (template != null) {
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

        // 1. Dispatch via SSE
        try {
            RealtimeEvent event = RealtimeEvent.unreadCountChanged(unreadCount, null);
            sseConnectionRegistry.sendEventToUser(userId, event);
        } catch (Exception ex) {
            log.warn("Failed to deliver SSE unread count update for user {}: {}", userId, ex.getMessage());
        }

        // 2. Legacy WebSocket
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

    public void sendNotificationRead(Long userId, Long notificationId, long unreadCount, Long tenantId) {
        if (userId == null) {
            return;
        }
        try {
            RealtimeEvent event = RealtimeEvent.notificationRead(notificationId, unreadCount, tenantId);
            sseConnectionRegistry.sendEventToUser(userId, event);
        } catch (Exception ex) {
            log.warn("Failed to deliver SSE notification.read event for user {}: {}", userId, ex.getMessage());
        }
        sendUnreadCountUpdate(userId, unreadCount);
    }

    public void sendNotificationUnread(Long userId, Long notificationId, long unreadCount, Long tenantId) {
        if (userId == null) {
            return;
        }
        try {
            RealtimeEvent event = RealtimeEvent.notificationUnread(notificationId, unreadCount, tenantId);
            sseConnectionRegistry.sendEventToUser(userId, event);
        } catch (Exception ex) {
            log.warn("Failed to deliver SSE notification.unread event for user {}: {}", userId, ex.getMessage());
        }
        sendUnreadCountUpdate(userId, unreadCount);
    }

    public void sendInboxChanged(Long userId, long unreadCount, Long tenantId, String reason) {
        if (userId == null) {
            return;
        }
        try {
            RealtimeEvent event = RealtimeEvent.inboxChanged(unreadCount, tenantId, reason);
            sseConnectionRegistry.sendEventToUser(userId, event);
        } catch (Exception ex) {
            log.warn("Failed to deliver SSE notification.inbox.changed event for user {}: {}", userId, ex.getMessage());
        }
        sendUnreadCountUpdate(userId, unreadCount);
    }
}
