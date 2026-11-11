package com.hyrrapp.modules.referral.model;

/**
 * Categorization of referral attribution conflicts and multi-touch interactions.
 * Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution.
 */
public enum ConflictClassification {
    DUPLICATE_INTERACTION,
    SAME_REFERRER_REPEAT,
    COMPETING_REFERRER,
    ATTRIBUTION_SCOPE_MISMATCH,
    APPLICATION_ATTRIBUTION_MISMATCH,
    CONCURRENT_ATTRIBUTION_CLAIM,
    INVALID_INCOMING_CLAIM,
    AUTHORIZED_CORRECTION_REQUEST
}

