package com.hyrrapp.modules.referral.dispute.enums;

/**
 * Concrete, auditable dispute resolution outcomes (Module 87).
 */
public enum DisputeResolutionOutcome {
    ORIGINAL_DECISION_UPHELD("Original Decision Upheld", false),
    REWARD_ELIGIBLE_UNISSUED("Reward Determined Eligible (Unissued)", true),
    REWARD_ISSUANCE_DISCREPANCY_CONFIRMED("Issuance Discrepancy Confirmed", true),
    INCORRECT_TRANSACTION_IDENTIFIED("Incorrect Ledger Transaction Identified", true),
    CREDIT_QUANTITY_CORRECTION_APPROVED("Credit Quantity Correction Approved", true),
    ATTRIBUTION_DISPUTE_RESOLVED("Attribution Dispute Resolved", true),
    REWARD_REVERSAL_CONFIRMED("Reward Reversal Confirmed Under Policy", false),
    REJECTED_INSUFFICIENT_EVIDENCE("Rejected Due to Insufficient Evidence", false),
    DISPUTE_WITHDRAWN("Dispute Withdrawn by Submitter", false),
    REFERRED_FOR_INVESTIGATION("Case Referred for Specialized Fraud Review", false);

    private final String description;
    private final boolean typicallyRequiresAdjustment;

    DisputeResolutionOutcome(String description, boolean typicallyRequiresAdjustment) {
        this.description = description;
        this.typicallyRequiresAdjustment = typicallyRequiresAdjustment;
    }

    public String getDescription() {
        return description;
    }

    public boolean isTypicallyRequiresAdjustment() {
        return typicallyRequiresAdjustment;
    }
}

