package com.hyrrapp.notification.exception;

import com.hyrrapp.notification.entity.NotificationLifecycleStatus;

/**
 * Thrown when an illegal lifecycle state transition is attempted on a Notification entity (Module 11).
 */
public class InvalidNotificationLifecycleTransitionException extends IllegalStateException {

    private final Long notificationId;
    private final NotificationLifecycleStatus currentStatus;
    private final NotificationLifecycleStatus attemptedStatus;

    public InvalidNotificationLifecycleTransitionException(Long notificationId,
                                                           NotificationLifecycleStatus currentStatus,
                                                           NotificationLifecycleStatus attemptedStatus,
                                                           String reason) {
        super(String.format("Invalid lifecycle transition for notification [id=%s]: cannot transition from %s to %s. %s",
                notificationId, currentStatus, attemptedStatus, reason != null ? reason : ""));
        this.notificationId = notificationId;
        this.currentStatus = currentStatus;
        this.attemptedStatus = attemptedStatus;
    }

    public Long getNotificationId() {
        return notificationId;
    }

    public NotificationLifecycleStatus getCurrentStatus() {
        return currentStatus;
    }

    public NotificationLifecycleStatus getAttemptedStatus() {
        return attemptedStatus;
    }
}

