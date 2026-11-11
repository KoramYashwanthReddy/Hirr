package com.hyrrapp.modules.referral.credits.enums;

/**
 * Explicitly distinguishes the 8 core business concepts in the Hirr Credits domain (Module 56 Section 4).
 */
public enum HirrCreditConceptCategory {
    MONETARY_AMOUNT("Actual ISO-4217 currency amount used for company funding, budgets, commissions, taxes, and double-entry accounting"),
    HIRR_CREDIT_QUANTITY("Non-monetary, non-withdrawable internal platform reward and redemption unit"),
    SUBSCRIPTION_ENTITLEMENT("Time-bounded or tier-bounded access to subscription features provisioned by SubscriptionActivationService"),
    FEATURE_USAGE_QUOTA("Metered feature consumption allowance such as resume parses, job postings, or candidate exports"),
    COMPANY_CAMPAIGN_FUNDING("Monetary funds deposited and allocated by a company tenant to back referral campaigns"),
    REFERRAL_REWARD_OBLIGATION("Earned or pending referral reward commitment tracked across recruitment and retention milestones"),
    PROMOTIONAL_CREDIT("Platform-authorized non-monetary promotional credit grant subject to promotional expiration policies"),
    CREDIT_REDEMPTION_TRANSACTION("Auditable reservation and consumption of available Hirr Credits in exchange for an eligible platform feature");

    private final String definition;

    HirrCreditConceptCategory(String definition) {
        this.definition = definition;
    }

    public String getDefinition() {
        return definition;
    }
}

