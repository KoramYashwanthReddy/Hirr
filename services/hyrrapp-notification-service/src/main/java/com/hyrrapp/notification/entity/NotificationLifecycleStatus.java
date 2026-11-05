package com.hyrrapp.notification.entity;

/**
 * Explicit lifecycle states of a Notification domain entity (Module 11).
 * Separates notification request acceptance/processing from delivery success.
 */
public enum NotificationLifecycleStatus {
    /**
     * Notification command has been accepted and validated by the domain layer.
     */
    ACCEPTED,

    /**
     * Notification is queued or awaiting deferred channel dispatch / preference evaluation.
     */
    PENDING,

    /**
     * Notification is actively being dispatched or processed by channel handlers.
     */
    PROCESSING,

    /**
     * Notification has completed processing across all intended channels.
     */
    COMPLETED,

    /**
     * Notification processing failed permanently across all channels.
     */
    FAILED,

    /**
     * Notification was cancelled prior to dispatch (e.g. underlying domain event rescinded).
     */
    CANCELLED,

    /**
     * Notification expired because its TTL or validity deadline passed before processing.
     */
    EXPIRED;

    /**
     * Indicates whether this lifecycle status is terminal (cannot transition further).
     */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED || this == EXPIRED;
    }
}

