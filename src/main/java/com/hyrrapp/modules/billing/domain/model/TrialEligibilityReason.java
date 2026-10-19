package com.hyrrapp.modules.billing.domain.model;

public enum TrialEligibilityReason {
    ELIGIBLE,
    PLAN_DOES_NOT_SUPPORT_TRIAL,
    TRIAL_ALREADY_CONSUMED,
    ACTIVE_SUBSCRIPTION_EXISTS,
    ACCOUNT_RESTRICTED,
    INCOMPATIBLE_AUDIENCE,
    UNAUTHORIZED
}
