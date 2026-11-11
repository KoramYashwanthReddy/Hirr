package com.hyrrapp.modules.referral.model;

/**
 * Status indicating whether a referral qualifies for monetary bounty reward consideration.
 * Strictly decoupled from pipeline entry eligibility (an eligible referral does not imply reward payable).
 */
public enum RewardEligibilityStatus {
    NOT_ELIGIBLE,
    PENDING_QUALIFICATION,
    QUALIFIED_PENDING_MILESTONE,
    MILESTONE_SATISFIED,
    FORFEITED_EARLY_RESIGNATION,
    REWARD_SETTLED
}

