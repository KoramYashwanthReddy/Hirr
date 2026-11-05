package com.hyrrapp.notification.entity;

/**
 * Delivery channels supported by the Notification Service (Module 11).
 * Separates channel intent from actual transport/provider implementations.
 */
public enum NotificationChannel {
    /** Persistent in-app user inbox (Operational) */
    IN_APP,

    /** Outbound transactional email (Operational) */
    EMAIL,

    /** Real-time WebSocket browser event delivery (Operational) */
    WEBSOCKET,

    /** Outbound partner webhook dispatch (Operational) */
    WEBHOOK,

    /** SMS mobile text messaging (Planned - Roadmap Module 22) */
    SMS,

    /** Mobile/Browser push notification service (Planned - Roadmap Module 25) */
    PUSH;

    /**
     * Returns true if the channel has an operational transport in the current service build.
     */
    public boolean isOperational() {
        return this == IN_APP || this == EMAIL || this == WEBSOCKET || this == WEBHOOK;
    }
}
