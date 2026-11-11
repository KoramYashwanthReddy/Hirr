package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Resource categories for the Referral Role-Based Access Control & Permission Matrix (Module 05).
 */
@Getter
@RequiredArgsConstructor
public enum ReferralPermissionCategory {

    ADMINISTRATION("Platform Administration & Audit"),
    DOMAIN("Referral Domain Metadata & Rules"),
    SCHEMA("Database Schema & Migration Readiness"),
    API_ARCHITECTURE("API Contracts & Error Diagnostics"),
    POLICY("Company Referral Policy Configuration"),
    CAMPAIGN("Referral Campaign Governance"),
    LINK_ATTRIBUTION("Referral Links & Attribution"),
    PIPELINE_APPLICATION("Referral Submissions & Pipeline"),
    REWARD_FINANCIAL("Reward Qualification & Financial Controls");

    private final String displayName;
}

