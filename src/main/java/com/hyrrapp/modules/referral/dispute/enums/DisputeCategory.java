package com.hyrrapp.modules.referral.dispute.enums;

/**
 * Controlled dispute categories reflecting real referral reward domain issues (Module 87).
 */
public enum DisputeCategory {
    REWARD_NOT_RECEIVED("Reward Not Received", "Eligible referral completed but reward credits were not issued"),
    REWARD_AMOUNT_DISPUTED("Reward Quantity Disputed", "Credit quantity issued differs from published policy tier"),
    REFERRAL_ATTRIBUTION_DISPUTED("Referral Attribution Disputed", "Candidate attribution conflict or missing link attribution"),
    REWARD_ELIGIBILITY_DISPUTED("Reward Eligibility Disputed", "Disagreement with automated disqualification or ineligibility evaluation"),
    DUPLICATE_REWARD_CONCERN("Duplicate Reward Concern", "Concerns regarding missing secondary micro-rewards or duplicate handling"),
    REWARD_REVERSAL_CONCERN("Reward Reversal Concern", "Reward was wrongfully reversed or early-termination clawback disputed"),
    CREDIT_EXPIRATION_CONCERN("Credit Expiration Concern", "Credits expired prematurely or during active hiring hold"),
    REDEMPTION_ROUTING_CONCERN("Redemption Routing Concern", "Redemption failed or misrouted regarding referral wallet"),
    OTHER("Other Referral Issue", "Other referral reward or lifecycle issue requiring operational review");

    private final String displayName;
    private final String description;

    DisputeCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}

