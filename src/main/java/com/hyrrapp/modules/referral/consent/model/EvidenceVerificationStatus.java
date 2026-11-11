package com.hyrrapp.modules.referral.consent.model;

/**
 * Review outcome status for submitted verification evidence.
 */
public enum EvidenceVerificationStatus {
    PENDING_REVIEW,
    ACCEPTED,
    REJECTED,
    ADDITIONAL_EVIDENCE_REQUESTED,
    SUPERSEDED,
    REVOKED;

    public boolean isApproved() {
        return this == ACCEPTED;
    }

    public boolean isTerminal() {
        return this == ACCEPTED || this == REJECTED || this == REVOKED;
    }
}

