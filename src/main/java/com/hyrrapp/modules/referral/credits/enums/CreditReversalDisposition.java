package com.hyrrapp.modules.referral.credits.enums;

/**
 * Authoritative domain dispositions when a referral credit reward eligibility changes (Module 56 Section 14).
 */
public enum CreditReversalDisposition {
    CANCEL_PENDING_REWARD,
    SUSPEND_PENDING_INVESTIGATION,
    REVERSE_AVAILABLE_CREDITS,
    PARTIAL_REVERSE_AND_FLAG_RECOVERY_RESTRICTION,
    FLAG_RECOVERY_RESTRICTION_NO_NEGATIVE_BALANCE,
    AUTHORIZE_NEGATIVE_BALANCE_WITH_POLICY,
    EXPIRED_CREDITS_AUDIT_RECORD_ONLY,
    IDEMPOTENT_ALREADY_REVERSED
}

