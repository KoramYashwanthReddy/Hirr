package com.hyrrapp.modules.jobs.enums;

/**
 * Authoritative Job Promotion lifecycle status machine (Module 18).
 * Manages states for scheduled, active, paused, expired, and cancelled job promotions.
 */
public enum JobPromotionStatus {
    DRAFT,
    SCHEDULED,
    ACTIVE,
    PAUSED,
    COMPLETED,
    CANCELLED,
    EXPIRED,
    REJECTED;

    public boolean isActive() {
        return this == ACTIVE;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED || this == EXPIRED || this == REJECTED;
    }

    public boolean canTransitionTo(JobPromotionStatus target) {
        if (this == target) {
            return true;
        }
        return switch (this) {
            case DRAFT -> target == SCHEDULED || target == ACTIVE || target == CANCELLED || target == REJECTED;
            case SCHEDULED -> target == ACTIVE || target == CANCELLED || target == REJECTED;
            case ACTIVE -> target == PAUSED || target == COMPLETED || target == CANCELLED || target == EXPIRED || target == REJECTED;
            case PAUSED -> target == ACTIVE || target == COMPLETED || target == CANCELLED || target == EXPIRED;
            case COMPLETED, CANCELLED, EXPIRED, REJECTED -> false;
        };
    }
}
