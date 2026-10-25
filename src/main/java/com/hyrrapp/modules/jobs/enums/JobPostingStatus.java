package com.hyrrapp.modules.jobs.enums;

/**
 * Formal recruitment job posting lifecycle status.
 * Replaces unvalidated strings with a validated lifecycle state machine.
 */
public enum JobPostingStatus {
    DRAFT,
    PENDING_APPROVAL,
    PUBLISHED,
    ACTIVE,
    PAUSED,
    CLOSED,
    ARCHIVED;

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
            case DRAFT -> target == PENDING_APPROVAL || target == PUBLISHED || target == ACTIVE || target == ARCHIVED;
            case PENDING_APPROVAL -> target == PUBLISHED || target == ACTIVE || target == DRAFT || target == ARCHIVED;
            case PUBLISHED, ACTIVE -> target == PAUSED || target == CLOSED || target == ARCHIVED;
            case PAUSED -> target == PUBLISHED || target == ACTIVE || target == CLOSED || target == ARCHIVED;
            case CLOSED -> target == ARCHIVED || target == DRAFT || target == PUBLISHED || target == ACTIVE;
            case ARCHIVED -> target == DRAFT; // Restoration to draft only
        };
    }
}
