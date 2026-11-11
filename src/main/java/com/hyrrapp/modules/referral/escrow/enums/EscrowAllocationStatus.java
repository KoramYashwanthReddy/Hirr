package com.hyrrapp.modules.referral.escrow.enums;

public enum EscrowAllocationStatus {
    PENDING,
    ALLOCATED,
    HELD_IN_ESCROW,
    MATURED,
    RELEASED,
    CANCELLED,
    FORFEITED;

    public boolean isTerminal() {
        return this == RELEASED || this == CANCELLED || this == FORFEITED;
    }
}

