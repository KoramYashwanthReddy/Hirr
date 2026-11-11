package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums;

import lombok.Getter;

/**
 * State machine stages for dual-control approval requests.
 */
@Getter
public enum ApprovalRequestStatus {
    PENDING_APPROVAL(false),
    APPROVED(false),
    REJECTED(true),
    CANCELLED(true),
    EXPIRED(true),
    EXECUTED(true),
    EXECUTION_FAILED(true);

    private final boolean terminal;

    ApprovalRequestStatus(boolean terminal) {
        this.terminal = terminal;
    }
}

