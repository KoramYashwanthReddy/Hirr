package com.hyrrapp.notification.entity;

import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;

/**
 * Module 17: Canonical Notification Priority Scale.
 *
 * Defines relative processing urgency at the policy boundary without bypassing
 * authentication, tenant isolation, rate limits, or recipient consent controls.
 */
public enum NotificationPriority {
    LOW(1),
    NORMAL(2),
    HIGH(3),
    CRITICAL(4);

    private final int rank;

    NotificationPriority(int rank) {
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }

    public boolean isHigherThan(NotificationPriority other) {
        return other != null && this.rank > other.rank;
    }

    public boolean isLowerThan(NotificationPriority other) {
        return other != null && this.rank < other.rank;
    }

    public static NotificationPriority defaultForPurpose(CommunicationPurpose purpose) {
        if (purpose == null) {
            return NORMAL;
        }
        return switch (purpose) {
            case ESSENTIAL_SECURITY_AND_COMPLIANCE -> CRITICAL;
            case VERIFICATION_WORKFLOW, SCHEDULE_AND_REMINDER -> HIGH;
            case RECRUITMENT_TRANSACTIONAL -> NORMAL;
            case OPTIONAL_GENERAL_AND_SOCIAL -> LOW;
        };
    }

    public static NotificationPriority clamp(
            NotificationPriority candidate,
            NotificationPriority minPriority,
            NotificationPriority maxPriority
    ) {
        NotificationPriority effective = candidate != null ? candidate : NORMAL;
        if (minPriority != null && effective.isLowerThan(minPriority)) {
            effective = minPriority;
        }
        if (maxPriority != null && effective.isHigherThan(maxPriority)) {
            effective = maxPriority;
        }
        return effective;
    }
}

