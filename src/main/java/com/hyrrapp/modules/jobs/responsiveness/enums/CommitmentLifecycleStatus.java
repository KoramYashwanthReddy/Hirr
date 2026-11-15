package com.hyrrapp.modules.jobs.responsiveness.enums;

public enum CommitmentLifecycleStatus {
    DRAFT,
    ACTIVE,
    EXPIRED,
    WITHDRAWN;

    public boolean isPubliclyVisible() {
        return this == ACTIVE;
    }

    public boolean canBeActivated() {
        return this == DRAFT;
    }

    public boolean canBeWithdrawn() {
        return this == ACTIVE || this == DRAFT;
    }
}

