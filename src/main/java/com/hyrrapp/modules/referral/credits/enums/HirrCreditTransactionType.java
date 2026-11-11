package com.hyrrapp.modules.referral.credits.enums;

/**
 * Authoritative Hirr Credits transaction categories and balance direction semantics (Module 56 Section 8).
 */
public enum HirrCreditTransactionType {
    REFERRAL_CREDIT_AWARD(true, false, false),
    PROMOTIONAL_CREDIT_AWARD(true, false, false),
    ADMINISTRATIVE_CREDIT_ADJUSTMENT(true, true, true),
    CREDIT_MATURATION(true, false, false),
    CREDIT_RESERVATION(false, true, false),
    CREDIT_CONSUMPTION(false, true, false),
    RESERVATION_RELEASE(true, false, false),
    CREDIT_EXPIRATION(false, true, false),
    REDEMPTION_REFUND(true, false, false),
    REWARD_REVERSAL(false, true, false),
    CORRECTION_TRANSACTION(true, true, true);

    private final boolean increasesAvailableBalance;
    private final boolean decreasesAvailableOrReservedBalance;
    private final boolean requiresAdminAuthorization;

    HirrCreditTransactionType(boolean increasesAvailableBalance,
                              boolean decreasesAvailableOrReservedBalance,
                              boolean requiresAdminAuthorization) {
        this.increasesAvailableBalance = increasesAvailableBalance;
        this.decreasesAvailableOrReservedBalance = decreasesAvailableOrReservedBalance;
        this.requiresAdminAuthorization = requiresAdminAuthorization;
    }

    public boolean isIncreasesAvailableBalance() {
        return increasesAvailableBalance;
    }

    public boolean isDecreasesAvailableOrReservedBalance() {
        return decreasesAvailableOrReservedBalance;
    }

    public boolean isRequiresAdminAuthorization() {
        return requiresAdminAuthorization;
    }
}

