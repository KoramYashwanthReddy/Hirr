package com.hyrrapp.modules.referral.model;

/**
 * Processing outcomes for observed referral interactions.
 * Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution.
 */
public enum ReferralInteractionOutcome {
    PROCESSED,
    DUPLICATE_IGNORED,
    CONFLICT_RECORDED,
    INELIGIBLE_REJECTED
}

