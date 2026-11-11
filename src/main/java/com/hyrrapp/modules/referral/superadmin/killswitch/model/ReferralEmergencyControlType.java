package com.hyrrapp.modules.referral.superadmin.killswitch.model;

/**
 * Supported emergency control types for Module 85 Kill-Switch Management.
 */
public enum ReferralEmergencyControlType {

    /**
     * Platform-wide master circuit breaker: halts all referral operations
     * (submissions, link creation, qualification decisions, credit awards, and background sweeps).
     */
    GLOBAL_REFERRAL_SUSPENSION("Global Referral Suspension", "Platform-wide master circuit breaker halting all referral creation, participation, qualification, and credit issuance"),

    /**
     * Blocks acceptance of new candidate referrals across the platform.
     */
    NEW_REFERRAL_SUBMISSIONS("New Referral Submissions", "Blocks new candidate referral submissions and application referral linking"),

    /**
     * Suspends candidate referral campaign participation and link distribution (global or per-campaign).
     */
    CAMPAIGN_PARTICIPATION("Campaign Participation", "Suspends candidate discovery, link generation, and sharing for referral campaigns"),

    /**
     * Prevents evaluation and commitment of new reward qualification decisions.
     */
    REWARD_QUALIFICATION("Reward Qualification", "Halts evaluation and commitment of candidate interview and hiring reward qualifications"),

    /**
     * Authoritative financial kill-switch: prevents committing any new Hirr Credits awards.
     */
    CREDIT_ISSUANCE("Hirr Credits Issuance", "Blocks committing new Hirr Credits awards across synchronous and asynchronous paths"),

    /**
     * Pauses scheduled jobs, batch sweeps, and asynchronous workers from initiating new processing runs.
     */
    BACKGROUND_PROCESSING("Background Workers", "Suspends scheduled maturation sweeps, expiration batches, and asynchronous worker tasks");

    private final String displayName;
    private final String description;

    ReferralEmergencyControlType(String displayName, String description) {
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

