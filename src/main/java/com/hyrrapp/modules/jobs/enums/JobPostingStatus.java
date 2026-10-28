package com.hyrrapp.modules.jobs.enums;

/**
 * Formal recruitment job posting lifecycle status (Module 07).
 * Implements authoritative state machine transitions across all HirrApp hiring workflows.
 */
public enum JobPostingStatus {
    DRAFT,
    PENDING_APPROVAL,
    SCHEDULED,
    PUBLISHED,
    ACTIVE,
    PAUSED,
    CLOSED,
    REJECTED,
    EXPIRED,
    ARCHIVED,
    SUSPENDED;

    /**
     * Determines whether candidates can discover and apply for this job publicly.
     */
    public boolean isPubliclyDiscoverable() {
        return this == PUBLISHED || this == ACTIVE;
    }

    /**
     * Validates whether transition to target status is permitted.
     */
    public boolean canTransitionTo(JobPostingStatus target) {
        if (this == target) {
            return true;
        }
        return switch (this) {
            case DRAFT -> target == PENDING_APPROVAL || target == SCHEDULED || target == PUBLISHED || target == ACTIVE || target == ARCHIVED || target == SUSPENDED;
            case PENDING_APPROVAL -> target == SCHEDULED || target == PUBLISHED || target == ACTIVE || target == REJECTED || target == DRAFT || target == ARCHIVED || target == SUSPENDED;
            case SCHEDULED -> target == PUBLISHED || target == ACTIVE || target == DRAFT || target == CLOSED || target == ARCHIVED || target == SUSPENDED;
            case PUBLISHED, ACTIVE -> target == PAUSED || target == CLOSED || target == EXPIRED || target == ARCHIVED || target == SUSPENDED;
            case PAUSED -> target == PUBLISHED || target == ACTIVE || target == CLOSED || target == EXPIRED || target == ARCHIVED || target == SUSPENDED;
            case CLOSED -> target == PUBLISHED || target == ACTIVE || target == DRAFT || target == ARCHIVED || target == SUSPENDED;
            case REJECTED -> target == DRAFT || target == PENDING_APPROVAL || target == ARCHIVED || target == SUSPENDED;
            case EXPIRED -> target == PUBLISHED || target == ACTIVE || target == DRAFT || target == CLOSED || target == ARCHIVED || target == SUSPENDED;
            case ARCHIVED -> target == DRAFT; // Restoration to draft only
            case SUSPENDED -> target == ACTIVE || target == PUBLISHED || target == DRAFT || target == CLOSED || target == ARCHIVED;
        };
    }

    public static JobPostingStatus fromString(String status) {
        if (status == null || status.isBlank()) {
            return DRAFT;
        }
        try {
            return valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DRAFT;
        }
    }
}
