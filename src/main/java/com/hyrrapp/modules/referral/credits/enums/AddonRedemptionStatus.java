package com.hyrrapp.modules.referral.credits.enums;

/**
 * Explicit state machine for Module 67 — Add-On Plan Redemption & Feature Entitlement Integration.
 */
public enum AddonRedemptionStatus {
    REQUESTED,
    VALIDATING,
    CREDITS_RESERVED,
    ACTIVATION_PENDING,
    COMPLETED,
    FAILED,
    CANCELLED,
    COMPENSATION_PENDING,
    COMPENSATED
}

