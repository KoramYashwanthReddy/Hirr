package com.hyrrapp.modules.jobs.postlaunch.enums;

import java.util.Set;

/**
 * Validated lifecycle state for Trusted Job Search defects.
 */
public enum DefectStatus {
    OPEN,
    TRIAGED,
    IN_PROGRESS,
    FIXED_PENDING_VERIFICATION,
    VERIFIED,
    CLOSED,
    REOPENED,
    DEFERRED;

    /**
     * Determines whether transitioning to target status is valid from current status.
     */
    public boolean canTransitionTo(DefectStatus target) {
        if (this == target) return true;
        return switch (this) {
            case OPEN -> Set.of(TRIAGED, IN_PROGRESS, DEFERRED).contains(target);
            case TRIAGED -> Set.of(IN_PROGRESS, DEFERRED, OPEN).contains(target);
            case IN_PROGRESS -> Set.of(FIXED_PENDING_VERIFICATION, DEFERRED).contains(target);
            case FIXED_PENDING_VERIFICATION -> Set.of(VERIFIED, REOPENED, IN_PROGRESS).contains(target);
            case VERIFIED -> Set.of(CLOSED, REOPENED).contains(target);
            case CLOSED -> Set.of(REOPENED).contains(target);
            case REOPENED -> Set.of(IN_PROGRESS, TRIAGED).contains(target);
            case DEFERRED -> Set.of(OPEN, TRIAGED).contains(target);
        };
    }
}

