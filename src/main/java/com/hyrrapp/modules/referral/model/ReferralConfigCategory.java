package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Canonical categories for referral configuration settings and feature flags (Module 08).
 */
@Getter
@RequiredArgsConstructor
public enum ReferralConfigCategory {
    GENERAL_SETTINGS("General Referral Settings", "Global and company-level controls for core referral subsystem availability."),
    REFERRAL_LIMITS("Referral Operational Limits", "Numeric bounds for daily submissions, active campaigns, link expiration, and campaign duration."),
    ELIGIBILITY_CONTROLS("Eligibility & Attribution Controls", "Candidate consent, anti-self-referral enforcement, and default attribution models."),
    OPERATIONAL_CONTROLS("Operational & Safety Controls", "Maintenance mode switches and fail-safe fallback policies."),
    FEATURE_FLAGS("Feature Flags & Controlled Rollout", "Centralized feature flags governing activation of referral capabilities across platform and company scopes.");

    private final String displayName;
    private final String description;
}

