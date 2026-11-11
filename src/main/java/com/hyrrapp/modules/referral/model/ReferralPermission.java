package com.hyrrapp.modules.referral.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Canonical permission identifiers for HirrApp Module 05: Referral Role-Based Access Control & Permission Matrix.
 * Follows the REFERRAL_<RESOURCE>_<ACTION> naming convention and enforces least-privilege boundaries.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralPermission {

    // 1. ADMINISTRATION (Platform-Level Architecture & RBAC Governance)
    REFERRAL_ADMINISTRATION_READ(
            ReferralPermissionCategory.ADMINISTRATION,
            ReferralPermissionScope.PLATFORM,
            "View platform-wide referral architecture readiness, integration component inventory, 89-module roadmap, and diagnostics.",
            false,
            false,
            false,
            false
    ),

    REFERRAL_ADMINISTRATION_MANAGE(
            ReferralPermissionCategory.ADMINISTRATION,
            ReferralPermissionScope.PLATFORM,
            "Create, update, remediate, and verify platform-wide referral architecture audit findings and readiness sweeps.",
            false,
            false,
            true,
            false
    ),

    REFERRAL_PERMISSION_MATRIX_READ(
            ReferralPermissionCategory.ADMINISTRATION,
            ReferralPermissionScope.AUTHENTICATED,
            "View referral permission definitions, role-to-permission matrix, and effective user permissions.",
            false,
            false,
            false,
            false
    ),

    REFERRAL_PERMISSION_EVALUATE(
            ReferralPermissionCategory.ADMINISTRATION,
            ReferralPermissionScope.COMPANY,
            "Execute authorization evaluation and privilege-escalation diagnostics within an authorized company or platform scope.",
            false,
            true,
            false,
            false
    ),

    // 2. DOMAIN METADATA & INVARIANTS (Module 02)
    REFERRAL_DOMAIN_READ(
            ReferralPermissionCategory.DOMAIN,
            ReferralPermissionScope.AUTHENTICATED,
            "View referral domain concepts, 25-rule business invariant catalogue, and policy boundary specifications.",
            false,
            false,
            false,
            false
    ),

    REFERRAL_DOMAIN_VALIDATE(
            ReferralPermissionCategory.DOMAIN,
            ReferralPermissionScope.COMPANY,
            "Execute candidate referral invariant validation against company referral policy boundaries.",
            false,
            true,
            false,
            false
    ),

    // 3. SCHEMA & MIGRATION FRAMEWORK (Module 03)
    REFERRAL_SCHEMA_READ(
            ReferralPermissionCategory.SCHEMA,
            ReferralPermissionScope.COMPANY,
            "Inspect referral PostgreSQL schema readiness, managed table metadata, and versioned migration history.",
            false,
            true,
            false,
            false
    ),

    REFERRAL_SCHEMA_VALIDATE(
            ReferralPermissionCategory.SCHEMA,
            ReferralPermissionScope.PLATFORM,
            "Trigger on-demand referral database schema constraint and integrity validation sweeps.",
            false,
            false,
            true,
            false
    ),

    // 4. API ARCHITECTURE & DIAGNOSTICS (Module 04)
    REFERRAL_API_METADATA_READ(
            ReferralPermissionCategory.API_ARCHITECTURE,
            ReferralPermissionScope.COMPANY,
            "Inspect registered referral REST endpoint contracts, standardized error code catalogue, and payload validation rules.",
            false,
            true,
            false,
            false
    ),

    REFERRAL_API_SIMULATE(
            ReferralPermissionCategory.API_ARCHITECTURE,
            ReferralPermissionScope.PLATFORM,
            "Execute diagnostic referral API error simulations to verify GlobalExceptionHandler normalization.",
            false,
            false,
            true,
            false
    ),

    // 5. COMPANY REFERRAL POLICY CONFIGURATION
    REFERRAL_POLICY_READ(
            ReferralPermissionCategory.POLICY,
            ReferralPermissionScope.COMPANY,
            "View company referral policy configuration, cooling-off days, probation requirements, and attribution settings.",
            false,
            true,
            false,
            false
    ),

    REFERRAL_POLICY_MANAGE(
            ReferralPermissionCategory.POLICY,
            ReferralPermissionScope.COMPANY,
            "Create or update company referral policy settings within an authorized company tenant.",
            false,
            true,
            true,
            false
    ),

    // 6. REFERRAL CAMPAIGN GOVERNANCE
    REFERRAL_CAMPAIGN_READ(
            ReferralPermissionCategory.CAMPAIGN,
            ReferralPermissionScope.COMPANY,
            "View company referral campaigns, eligible job vacancies, and bounty configurations.",
            false,
            true,
            false,
            false
    ),

    REFERRAL_CAMPAIGN_MANAGE(
            ReferralPermissionCategory.CAMPAIGN,
            ReferralPermissionScope.COMPANY,
            "Create, configure, activate, or pause referral campaigns within an authorized company tenant.",
            false,
            true,
            true,
            false
    ),

    // 7. REFERRAL LINKS & ATTRIBUTION
    REFERRAL_LINK_OWN_READ(
            ReferralPermissionCategory.LINK_ATTRIBUTION,
            ReferralPermissionScope.PERSONAL,
            "View personal referral tracking links, share tokens, and attribution metrics owned by the authenticated user.",
            true,
            false,
            false,
            false
    ),

    REFERRAL_LINK_OWN_CREATE(
            ReferralPermissionCategory.LINK_ATTRIBUTION,
            ReferralPermissionScope.PERSONAL,
            "Generate a personal referral tracking link for an eligible open job campaign.",
            true,
            false,
            false,
            false
    ),

    // 8. REFERRAL SUBMISSIONS & PIPELINE
    REFERRAL_SUBMISSION_OWN_READ(
            ReferralPermissionCategory.PIPELINE_APPLICATION,
            ReferralPermissionScope.PERSONAL,
            "View personal candidate referral submissions and pipeline status owned by the authenticated referrer.",
            true,
            false,
            false,
            false
    ),

    REFERRAL_SUBMISSION_OWN_CREATE(
            ReferralPermissionCategory.PIPELINE_APPLICATION,
            ReferralPermissionScope.PERSONAL,
            "Submit a new candidate referral for an eligible job vacancy (subject to anti-self-referral rule REF-DOM-010).",
            true,
            false,
            false,
            false
    ),

    REFERRAL_PIPELINE_COMPANY_READ(
            ReferralPermissionCategory.PIPELINE_APPLICATION,
            ReferralPermissionScope.COMPANY,
            "View referred candidate applications and attribution records within the authorized company recruitment pipeline.",
            false,
            true,
            false,
            false
    ),

    REFERRAL_PIPELINE_COMPANY_EVALUATE(
            ReferralPermissionCategory.PIPELINE_APPLICATION,
            ReferralPermissionScope.COMPANY,
            "Review and evaluate referred candidates within the company recruitment workflow.",
            false,
            true,
            false,
            false
    ),

    // 9. REWARD QUALIFICATION & FINANCIAL CONTROLS (Strict Decoupling & Fail-Closed Lock)
    REFERRAL_REWARD_OWN_READ(
            ReferralPermissionCategory.REWARD_FINANCIAL,
            ReferralPermissionScope.PERSONAL,
            "View personal referral reward eligibility and milestone verification status.",
            true,
            false,
            false,
            false
    ),

    REFERRAL_REWARD_COMPANY_READ(
            ReferralPermissionCategory.REWARD_FINANCIAL,
            ReferralPermissionScope.COMPANY,
            "View company referral reward eligibility records and milestone statuses.",
            false,
            true,
            false,
            false
    ),

    REFERRAL_FINANCIAL_DISBURSE(
            ReferralPermissionCategory.REWARD_FINANCIAL,
            ReferralPermissionScope.PLATFORM,
            "Authorize or execute financial bounty disbursement and ledger settlement (Denied by default until financial escrow/payout workflow is active).",
            false,
            true,
            true,
            true
    );

    private final ReferralPermissionCategory category;
    private final ReferralPermissionScope scope;
    private final String description;
    private final boolean ownershipRequired;
    private final boolean companyContextRequired;
    private final boolean highRisk;
    private final boolean deniedByDefault;

    @JsonCreator
    public static ReferralPermission fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        for (ReferralPermission permission : values()) {
            if (permission.name().equalsIgnoreCase(normalized)) {
                return permission;
            }
        }
        throw new IllegalArgumentException("Unknown referral permission: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}

