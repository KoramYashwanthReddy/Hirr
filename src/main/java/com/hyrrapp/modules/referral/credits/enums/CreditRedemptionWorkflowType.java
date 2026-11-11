package com.hyrrapp.modules.referral.credits.enums;

/**
 * Authoritative credit redemption workflow categories tracked by the Module 70
 * Failure Recovery, Idempotency & Reconciliation Engine (Modules 66–69).
 */
public enum CreditRedemptionWorkflowType {
    SUBSCRIPTION_REDEMPTION("CSRED-", "Subscription Plan Credit Redemption (Module 66)"),
    ADDON_REDEMPTION("CARED-", "Add-On Plan & Feature Entitlement Redemption (Module 67)"),
    RESUME_INTELLIGENCE("RCROP-", "Resume Intelligence, Parsing & Profile Enrichment (Module 68)"),
    RECRUITMENT_FEATURE("RFCRED-", "Job Campaigns, Featured Listings & Recruitment Feature (Module 69)");

    private final String referencePrefix;
    private final String displayName;

    CreditRedemptionWorkflowType(String referencePrefix, String displayName) {
        this.referencePrefix = referencePrefix;
        this.displayName = displayName;
    }

    public String getReferencePrefix() {
        return referencePrefix;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static CreditRedemptionWorkflowType fromOperationReference(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        String upper = reference.trim().toUpperCase();
        for (CreditRedemptionWorkflowType type : values()) {
            if (upper.startsWith(type.referencePrefix)) {
                return type;
            }
        }
        return null;
    }
}

