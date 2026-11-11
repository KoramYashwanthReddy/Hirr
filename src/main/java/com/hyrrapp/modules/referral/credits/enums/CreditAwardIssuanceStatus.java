package com.hyrrapp.modules.referral.credits.enums;

/**
 * Processing and execution lifecycle states for credit award issuance (Module 62 Section 12).
 */
public enum CreditAwardIssuanceStatus {
    PENDING_QUALIFICATION,
    PENDING_APPROVAL,
    APPROVED,
    PROCESSING,
    ISSUED,
    REJECTED,
    CANCELLED,
    TEMPORARILY_BLOCKED,
    FAILED
}

