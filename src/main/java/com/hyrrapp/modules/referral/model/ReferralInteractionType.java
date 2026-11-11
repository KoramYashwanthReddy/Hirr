package com.hyrrapp.modules.referral.model;

/**
 * Observed referral interaction events across the multi-touch lifecycle.
 * Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution.
 */
public enum ReferralInteractionType {
    REFERRAL_LINK_VISITED,
    REFERRAL_CONTEXT_REUSED,
    ATTRIBUTION_ESTABLISHED,
    EXISTING_ATTRIBUTION_PRESERVED,
    ATTRIBUTION_CONFLICT_DETECTED,
    ATTRIBUTION_CONFLICT_RESOLVED,
    ATTRIBUTION_ASSOCIATED_WITH_APPLICATION,
    ATTRIBUTION_CORRECTED
}

