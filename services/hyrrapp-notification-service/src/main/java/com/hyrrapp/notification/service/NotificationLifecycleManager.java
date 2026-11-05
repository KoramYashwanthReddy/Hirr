package com.hyrrapp.notification.service;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.exception.InvalidNotificationLifecycleTransitionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Centralized domain lifecycle manager governing state transitions for Notifications (Module 11).
 * Rejects illegal state jumps and enforces terminal boundaries.
 */
@Slf4j
@Service
public class NotificationLifecycleManager {

    private static final Map<NotificationLifecycleStatus, Set<NotificationLifecycleStatus>> VALID_TRANSITIONS =
            new EnumMap<>(NotificationLifecycleStatus.class);

    static {
        // From ACCEPTED: can move to PENDING (queued/deferred), PROCESSING (immediate dispatch), CANCELLED, EXPIRED, or FAILED
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.ACCEPTED, Set.of(
                NotificationLifecycleStatus.PENDING,
                NotificationLifecycleStatus.PROCESSING,
                NotificationLifecycleStatus.CANCELLED,
                NotificationLifecycleStatus.EXPIRED,
                NotificationLifecycleStatus.FAILED
        ));

        // From PENDING: can move to PROCESSING (picked up by worker), CANCELLED, EXPIRED, or FAILED
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.PENDING, Set.of(
                NotificationLifecycleStatus.PROCESSING,
                NotificationLifecycleStatus.CANCELLED,
                NotificationLifecycleStatus.EXPIRED,
                NotificationLifecycleStatus.FAILED
        ));

        // From PROCESSING: can move to COMPLETED (success), FAILED (error), PENDING (retry/backoff), or EXPIRED
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.PROCESSING, Set.of(
                NotificationLifecycleStatus.COMPLETED,
                NotificationLifecycleStatus.FAILED,
                NotificationLifecycleStatus.PENDING,
                NotificationLifecycleStatus.EXPIRED
        ));

        // Terminal states cannot transition to any other status
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.COMPLETED, Collections.emptySet());
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.FAILED, Collections.emptySet());
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.CANCELLED, Collections.emptySet());
        VALID_TRANSITIONS.put(NotificationLifecycleStatus.EXPIRED, Collections.emptySet());
    }

    /**
     * Determines whether a transition from current to target status is valid.
     */
    public boolean canTransition(NotificationLifecycleStatus current, NotificationLifecycleStatus target) {
        if (current == null || target == null) {
            return false;
        }
        if (current == target) {
            return true;
        }
        Set<NotificationLifecycleStatus> allowed = VALID_TRANSITIONS.getOrDefault(current, Collections.emptySet());
        return allowed.contains(target);
    }

    /**
     * Validates and executes a lifecycle transition on a Notification instance.
     * Throws InvalidNotificationLifecycleTransitionException if transition is rejected.
     */
    public void transition(Notification notification, NotificationLifecycleStatus targetStatus, String reason) {
        if (notification == null) {
            throw new IllegalArgumentException("Notification entity must not be null");
        }
        if (targetStatus == null) {
            throw new IllegalArgumentException("Target lifecycle status must not be null");
        }

        NotificationLifecycleStatus current = notification.getLifecycleStatus() != null
                ? notification.getLifecycleStatus()
                : NotificationLifecycleStatus.ACCEPTED;

        if (current == targetStatus) {
            return;
        }

        // Automatic expiration check: if deadline has passed, redirect target to EXPIRED
        if (notification.getExpiresAt() != null && LocalDateTime.now().isAfter(notification.getExpiresAt())) {
            log.info("Notification [id={}] TTL expired at {}. Enforcing EXPIRED status.",
                    notification.getId(), notification.getExpiresAt());
            targetStatus = NotificationLifecycleStatus.EXPIRED;
        }

        if (!canTransition(current, targetStatus)) {
            log.warn("Illegal lifecycle transition attempted on notification [id={}]: {} -> {}",
                    notification.getId(), current, targetStatus);
            throw new InvalidNotificationLifecycleTransitionException(
                    notification.getId(), current, targetStatus, reason
            );
        }

        log.info("Transitioning notification [id={}] from {} to {} (reason: {})",
                notification.getId(), current, targetStatus, reason != null ? reason : "none");

        notification.setLifecycleStatus(targetStatus);
        notification.setUpdatedAt(LocalDateTime.now());
    }
}

