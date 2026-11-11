package com.hyrrapp.modules.referral.dispute.enums;

/**
 * Types of authorized corrective financial operations supported by the Hirr Credits ledger (Module 87).
 */
public enum CreditAdjustmentType {
    CORRECTIVE_CREDIT_ISSUANCE(true, "Issuing missing or under-awarded eligible referral credits"),
    CORRECTIVE_CREDIT_DEDUCTION(false, "Debiting accidentally over-credited or duplicate credits"),
    REVERSAL_RESTORATION(true, "Restoring credits following an approved reversal cancellation"),
    MANUAL_DISPUTE_ADJUSTMENT(true, "Authorized dispute adjustment with specific policy justification");

    private final boolean increasesBalance;
    private final String description;

    CreditAdjustmentType(boolean increasesBalance, String description) {
        this.increasesBalance = increasesBalance;
        this.description = description;
    }

    public boolean isIncreasesBalance() {
        return increasesBalance;
    }

    public String getDescription() {
        return description;
    }
}

