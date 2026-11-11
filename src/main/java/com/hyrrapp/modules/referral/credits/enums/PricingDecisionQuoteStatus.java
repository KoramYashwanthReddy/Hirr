package com.hyrrapp.modules.referral.credits.enums;

/**
 * Lifecycle state of an auditable credit pricing decision/quote (Module 65 Sections 5, 7 & 10).
 */
public enum PricingDecisionQuoteStatus {
    QUOTED,
    BOUND_TO_RESERVATION,
    CONSUMED,
    EXPIRED,
    REJECTED
}

