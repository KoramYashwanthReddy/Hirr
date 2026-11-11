package com.hyrrapp.modules.referral.escrow.enums;

public enum PendingPayableStatus {
    PENDING_MATURATION,
    READY_FOR_PAYOUT,
    PAID,
    CANCELLED,
    FORFEITED;

    public boolean isPayable() {
        return this == READY_FOR_PAYOUT;
    }

    public boolean isTerminal() {
        return this == PAID || this == CANCELLED || this == FORFEITED;
    }
}

