package com.hyrrapp.modules.referral.model;

/**
 * Recommended operational disposition for a referral risk assessment (Module 19).
 * Adverse actions require human review and authorized policy enforcement.
 */
public enum RiskRecommendedAction {
    ALLOW,
    MONITOR,
    REQUIRE_REVIEW,
    TEMPORARILY_RESTRICT
}

