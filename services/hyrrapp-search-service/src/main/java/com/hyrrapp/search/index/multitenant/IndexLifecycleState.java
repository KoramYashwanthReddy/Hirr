package com.hyrrapp.search.index.multitenant;

import java.util.Set;

/**
 * Controlled lifecycle states and transition rules for HUSP search indices.
 */
public enum IndexLifecycleState {

    PLANNED,
    PROVISIONING,
    ACTIVE,
    DEGRADED,
    MIGRATING,
    READ_ONLY,
    RETIRING,
    RETIRED,
    FAILED;

    public boolean canTransitionTo(IndexLifecycleState target) {
        if (target == null) return false;
        if (this == target) return true; // idempotent self-transition

        return switch (this) {
            case PLANNED -> target == PROVISIONING || target == FAILED;
            case PROVISIONING -> target == ACTIVE || target == FAILED;
            case ACTIVE -> Set.of(DEGRADED, READ_ONLY, MIGRATING, RETIRING, FAILED).contains(target);
            case DEGRADED -> Set.of(ACTIVE, READ_ONLY, FAILED).contains(target);
            case MIGRATING -> Set.of(ACTIVE, RETIRING, FAILED, DEGRADED).contains(target);
            case READ_ONLY -> Set.of(ACTIVE, RETIRING).contains(target);
            case RETIRING -> Set.of(RETIRED, ACTIVE).contains(target);
            case RETIRED -> target == PLANNED;
            case FAILED -> target == PROVISIONING || target == PLANNED;
        };
    }

    public boolean isReadPermitted() {
        return this == ACTIVE || this == DEGRADED || this == MIGRATING || this == READ_ONLY || this == RETIRING;
    }

    public boolean isWritePermitted() {
        return this == ACTIVE || this == DEGRADED || this == MIGRATING;
    }
}

