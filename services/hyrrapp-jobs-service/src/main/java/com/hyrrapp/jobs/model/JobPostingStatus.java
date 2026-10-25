package com.hyrrapp.jobs.model;

import java.util.Set;

/**
 * Enterprise Job Lifecycle state model for HirrApp Jobs Service.
 * Governs lifecycle invariants, valid state machine transitions, and discovery eligibility.
 */
public enum JobPostingStatus {
    DRAFT,
    PENDING_APPROVAL,
    PUBLISHED,
    ACTIVE,
    PAUSED,
    CLOSED,
    ARCHIVED;

    public boolean isPubliclyDiscoverable() {
        return this == PUBLISHED || this == ACTIVE;
    }

    public boolean canAcceptApplications() {
        return this == PUBLISHED || this == ACTIVE;
    }

    public boolean canTransitionTo(JobPostingStatus target) {
        if (target == null || this == target) {
            return false;
        }

        return switch (this) {
            case DRAFT -> target == PENDING_APPROVAL || target == PUBLISHED || target == ACTIVE || target == ARCHIVED;
            case PENDING_APPROVAL -> target == PUBLISHED || target == ACTIVE || target == DRAFT || target == ARCHIVED;
            case PUBLISHED -> target == ACTIVE || target == PAUSED || target == CLOSED || target == ARCHIVED;
            case ACTIVE -> target == PAUSED || target == CLOSED || target == ARCHIVED;
            case PAUSED -> target == ACTIVE || target == PUBLISHED || target == CLOSED || target == ARCHIVED;
            case CLOSED -> target == ACTIVE || target == PUBLISHED || target == ARCHIVED;
            case ARCHIVED -> false; // Terminal state
        };
    }

    public static Set<JobPostingStatus> getPublicStatuses() {
        return Set.of(PUBLISHED, ACTIVE);
    }
}
