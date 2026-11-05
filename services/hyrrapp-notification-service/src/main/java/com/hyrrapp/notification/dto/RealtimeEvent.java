package com.hyrrapp.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RealtimeEvent {

    @Builder.Default
    private String eventId = UUID.randomUUID().toString();

    private String eventType;

    @Builder.Default
    private int schemaVersion = 1;

    private Long notificationId;
    private Long unreadCount;
    private Long tenantId;

    @Builder.Default
    private Instant timestamp = Instant.now();

    private String correlationId;
    private String reason;

    public static RealtimeEvent notificationCreated(Long notifId, Long unread, Long tenantId, String correlationId) {
        return RealtimeEvent.builder()
                .eventType("notification.created")
                .notificationId(notifId)
                .unreadCount(unread)
                .tenantId(tenantId)
                .correlationId(correlationId)
                .build();
    }

    public static RealtimeEvent notificationRead(Long notifId, Long unread, Long tenantId) {
        return RealtimeEvent.builder()
                .eventType("notification.read")
                .notificationId(notifId)
                .unreadCount(unread)
                .tenantId(tenantId)
                .build();
    }

    public static RealtimeEvent notificationUnread(Long notifId, Long unread, Long tenantId) {
        return RealtimeEvent.builder()
                .eventType("notification.unread")
                .notificationId(notifId)
                .unreadCount(unread)
                .tenantId(tenantId)
                .build();
    }

    public static RealtimeEvent unreadCountChanged(Long unread, Long tenantId) {
        return RealtimeEvent.builder()
                .eventType("notification.unread-count.changed")
                .unreadCount(unread)
                .tenantId(tenantId)
                .build();
    }

    public static RealtimeEvent inboxChanged(Long unread, Long tenantId, String reason) {
        return RealtimeEvent.builder()
                .eventType("notification.inbox.changed")
                .unreadCount(unread)
                .tenantId(tenantId)
                .reason(reason)
                .build();
    }

    public static RealtimeEvent heartbeat() {
        return RealtimeEvent.builder()
                .eventType("heartbeat")
                .build();
    }
}

