package com.hyrrapp.modules.referral.credits.enums;

/**
 * Defines credit ownership categories and strict non-interchangeability rules (Module 56 Section 5).
 */
public enum HirrCreditAccountType {
    INDIVIDUAL_CREDIT_ACCOUNT,
    COMPANY_CREDIT_ACCOUNT,
    PLATFORM_PROMOTIONAL_SOURCE;

    public boolean canOwnBalance() {
        return this == INDIVIDUAL_CREDIT_ACCOUNT || this == COMPANY_CREDIT_ACCOUNT;
    }

    public boolean isInterchangeableWith(HirrCreditAccountType other) {
        if (other == null) {
            return false;
        }
        return this == other && this != PLATFORM_PROMOTIONAL_SOURCE;
    }

    public boolean canRedeemTarget(HirrCreditAccountType requiredAccountType) {
        if (requiredAccountType == null || this == PLATFORM_PROMOTIONAL_SOURCE) {
            return false;
        }
        return this == requiredAccountType;
    }
}

