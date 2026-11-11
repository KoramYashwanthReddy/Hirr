package com.hyrrapp.modules.referral.ledger.enums;

public enum PostingStatus {
    DRAFT,
    POSTED,
    COMPENSATED,
    REJECTED,
    FAILED;

    public boolean canTransitionTo(PostingStatus target) {
        if (target == null) return false;
        if (this == target) return true;
        return switch (this) {
            case DRAFT -> target == POSTED || target == REJECTED || target == FAILED;
            case POSTED -> target == COMPENSATED;
            case COMPENSATED, REJECTED, FAILED -> false; // Terminal states
        };
    }

    public boolean isImmutable() {
        return this == POSTED || this == COMPENSATED;
    }
}
