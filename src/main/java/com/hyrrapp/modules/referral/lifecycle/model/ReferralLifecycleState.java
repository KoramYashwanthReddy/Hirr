package com.hyrrapp.modules.referral.lifecycle.model;

import com.hyrrapp.modules.referral.model.ReferralStatus;

/**
 * Authoritative referral lifecycle states for Module 31.
 */
public enum ReferralLifecycleState {
    DRAFT(false),
    SUBMITTED(false),
    PENDING_CANDIDATE_ACTION(false),
    CANDIDATE_ACCEPTED(false),
    ELIGIBILITY_PENDING(false),
    ELIGIBLE(false),
    APPLICATION_LINKED(false),
    IN_RECRUITMENT(false),
    REQUIRES_REVIEW(false),
    COMPLETED(true),
    DISQUALIFIED(true),
    EXPIRED(true),
    CANCELLED(true);

    private final boolean terminal;

    ReferralLifecycleState(boolean terminal) {
        this.terminal = terminal;
    }

    public boolean isTerminal() {
        return terminal;
    }

    /**
     * Maps lifecycle state to the backward-compatible legacy ReferralStatus.
     */
    public ReferralStatus toLegacyStatus() {
        return switch (this) {
            case DRAFT, SUBMITTED, PENDING_CANDIDATE_ACTION -> ReferralStatus.SUBMITTED;
            case CANDIDATE_ACCEPTED, ELIGIBILITY_PENDING, ELIGIBLE, APPLICATION_LINKED -> ReferralStatus.ACCEPTED;
            case IN_RECRUITMENT, REQUIRES_REVIEW -> ReferralStatus.UNDER_REVIEW;
            case DISQUALIFIED -> ReferralStatus.DISQUALIFIED;
            case EXPIRED -> ReferralStatus.EXPIRED;
            case COMPLETED, CANCELLED -> ReferralStatus.ARCHIVED;
        };
    }
}

