package com.hyrrapp.modules.referral.credits.enums;

/**
 * Distinguishes the business source of a credit award or movement from the owner of the credit account (Module 56 Section 5).
 */
public enum HirrCreditSourceType {
    REFERRAL_HIRING_REWARD,
    REFERRAL_INTERVIEW_MICRO_REWARD,
    COMPANY_CAMPAIGN_INCENTIVE,
    PLATFORM_PROMOTIONAL_GRANT,
    ADMINISTRATIVE_ADJUSTMENT,
    REDEMPTION_RELEASE_OR_REFUND,
    RECONCILIATION_CORRECTION,
    GENERAL_LEDGER_TRANSACTION
}

