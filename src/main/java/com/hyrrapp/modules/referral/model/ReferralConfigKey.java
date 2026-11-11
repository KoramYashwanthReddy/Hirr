package com.hyrrapp.modules.referral.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Centralized, typed catalogue of all supported referral configuration settings and feature flags
 * for Module 08: Referral Configuration Management & Feature Flag Framework.
 */
@Getter
@RequiredArgsConstructor
public enum ReferralConfigKey {

    // =========================================================================
    // CATEGORY A — GENERAL REFERRAL SETTINGS
    // =========================================================================
    REFERRAL_SUBSYSTEM_ENABLED(
            "referral.subsystem.enabled",
            "Referral Subsystem Enabled",
            "Master platform switch controlling whether the HirrApp Referral & Bounty Platform is active globally. When false, all referral operations are blocked.",
            ReferralConfigCategory.GENERAL_SETTINGS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.PLATFORM,
            true,
            false,
            true,
            true,
            null,
            null,
            List.of(),
            "Disabling this setting immediately halts all referral submissions, link generations, and campaign activations across all tenants.",
            "Fails closed (false) if corrupted; defaults to true at bootstrap.",
            List.of("ReferralAuditServiceImpl.submitReferralWithAudit", "ReferralConfigurationService.verifyReferralSubmissionAllowed", "ReferralFeatureFlagService")
    ),

    REFERRAL_LINK_CREATION_ENABLED(
            "referral.link_creation.enabled",
            "Referral Link Generation Enabled",
            "Controls whether eligible referrers may generate personal referral tracking links.",
            ReferralConfigCategory.GENERAL_SETTINGS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            true,
            null,
            null,
            List.of(),
            "If disabled at the platform level, company overrides cannot re-enable link creation.",
            "Defaults to true when unset.",
            List.of("ReferralConfigurationService.verifyReferralLinkCreationAllowed")
    ),

    REFERRAL_SUBMISSION_ENABLED(
            "referral.submission.enabled",
            "Candidate Referral Submission Enabled",
            "Controls whether new candidate referrals may be submitted into the recruitment pipeline.",
            ReferralConfigCategory.GENERAL_SETTINGS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            true,
            null,
            null,
            List.of(),
            "If disabled globally or during maintenance mode, company overrides cannot bypass the restriction.",
            "Defaults to true when unset.",
            List.of("ReferralAuditServiceImpl.submitReferralWithAudit", "ReferralConfigurationService.verifyReferralSubmissionAllowed")
    ),

    REFERRAL_CAMPAIGN_DISCOVERY_ENABLED(
            "referral.campaign_discovery.enabled",
            "Referral Campaign Discovery Enabled",
            "Controls whether active referral campaigns are visible to eligible referrers in the discovery portal.",
            ReferralConfigCategory.GENERAL_SETTINGS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            null,
            null,
            List.of(),
            "Tenant-scoped visibility control; does not bypass RBAC or tenant isolation.",
            "Defaults to true when unset.",
            List.of("ReferralConfigurationService.isCampaignDiscoveryEnabled")
    ),

    // =========================================================================
    // CATEGORY B — REFERRAL LIMITS
    // =========================================================================
    MAX_REFERRALS_PER_USER_PER_DAY(
            "referral.limits.max_referrals_per_day",
            "Max Referrals Per User Per Day",
            "Maximum number of candidate referrals an individual referrer may submit within a 24-hour window.",
            ReferralConfigCategory.REFERRAL_LIMITS,
            ReferralConfigValueType.INTEGER,
            "25",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            BigDecimal.valueOf(1),
            BigDecimal.valueOf(500),
            List.of(),
            "Protects pipeline against automated bulk spam submissions.",
            "Defaults to 25 referrals/day.",
            List.of("ReferralConfigurationService.verifyReferralSubmissionAllowed")
    ),

    MAX_ACTIVE_CAMPAIGNS_PER_COMPANY(
            "referral.limits.max_active_campaigns",
            "Max Active Campaigns Per Company",
            "Maximum number of concurrent ACTIVE referral campaigns permitted for a single company tenant.",
            ReferralConfigCategory.REFERRAL_LIMITS,
            ReferralConfigValueType.INTEGER,
            "20",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            BigDecimal.valueOf(1),
            BigDecimal.valueOf(200),
            List.of(),
            "Bounds tenant campaign proliferation within permitted operational capacity.",
            "Defaults to 20 active campaigns.",
            List.of("ReferralConfigurationService.verifyCampaignLimits")
    ),

    REFERRAL_LINK_EXPIRATION_DAYS(
            "referral.limits.link_expiration_days",
            "Default Referral Link Expiration (Days)",
            "Default number of days before a newly generated referral tracking link expires.",
            ReferralConfigCategory.REFERRAL_LIMITS,
            ReferralConfigValueType.INTEGER,
            "30",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            BigDecimal.valueOf(1),
            BigDecimal.valueOf(365),
            List.of(),
            "Limits attribution window exposure for shared tracking links.",
            "Defaults to 30 days.",
            List.of("ReferralConfigurationService.resolveDefaultLinkExpirationDays")
    ),

    MIN_CAMPAIGN_DURATION_DAYS(
            "referral.limits.min_campaign_duration_days",
            "Minimum Campaign Duration (Days)",
            "Minimum permitted duration in days for a referral campaign schedule (must not exceed max_campaign_duration_days).",
            ReferralConfigCategory.REFERRAL_LIMITS,
            ReferralConfigValueType.INTEGER,
            "7",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            BigDecimal.valueOf(1),
            BigDecimal.valueOf(90),
            List.of(),
            "Cross-validated with referral.limits.max_campaign_duration_days.",
            "Defaults to 7 days.",
            List.of("ReferralConfigurationService.verifyCampaignLimits")
    ),

    MAX_CAMPAIGN_DURATION_DAYS(
            "referral.limits.max_campaign_duration_days",
            "Maximum Campaign Duration (Days)",
            "Maximum permitted duration in days for a referral campaign schedule (must be >= min_campaign_duration_days).",
            ReferralConfigCategory.REFERRAL_LIMITS,
            ReferralConfigValueType.INTEGER,
            "180",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            BigDecimal.valueOf(7),
            BigDecimal.valueOf(730),
            List.of(),
            "Cross-validated with referral.limits.min_campaign_duration_days.",
            "Defaults to 180 days.",
            List.of("ReferralConfigurationService.verifyCampaignLimits")
    ),

    // =========================================================================
    // CATEGORY C — ELIGIBILITY CONTROLS
    // =========================================================================
    ENFORCE_ANTI_SELF_REFERRAL(
            "referral.eligibility.enforce_anti_self_referral",
            "Enforce Anti-Self-Referral Invariant (REF-DOM-010)",
            "Mandatory security and domain invariant prohibiting any user from referring themselves for an open role.",
            ReferralConfigCategory.ELIGIBILITY_CONTROLS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.PLATFORM,
            false, // IMMUTABLE
            false,
            true,  // Mandatory security restriction
            true,
            null,
            null,
            List.of(),
            "Immutable security invariant (REF-DOM-010). Cannot be disabled by platform or company administrators.",
            "Always enforced (true); fails closed if missing.",
            List.of("ReferralDomainValidationServiceImpl", "ReferralAuditServiceImpl.submitReferralWithAudit")
    ),

    REQUIRE_CANDIDATE_CONSENT(
            "referral.eligibility.require_candidate_consent",
            "Require Candidate Consent Attestation",
            "Requires the referrer to attest that the referred candidate has consented to being referred before submission.",
            ReferralConfigCategory.ELIGIBILITY_CONTROLS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            null,
            null,
            List.of(),
            "Supports privacy and candidate consent compliance.",
            "Defaults to true.",
            List.of("ReferralConfigurationService.isCandidateConsentRequired")
    ),

    DEFAULT_ATTRIBUTION_MODEL(
            "referral.eligibility.default_attribution_model",
            "Default Referral Attribution Model",
            "Determines how credit is assigned when multiple referrers share links with the same candidate.",
            ReferralConfigCategory.ELIGIBILITY_CONTROLS,
            ReferralConfigValueType.ENUM,
            "FIRST_TOUCH",
            ReferralConfigScope.BOTH,
            true,
            false,
            false,
            false,
            null,
            null,
            List.of("FIRST_TOUCH", "LAST_TOUCH", "LINEAR_SPLIT"),
            "Governs default attribution resolution for new company referral policies.",
            "Defaults to FIRST_TOUCH.",
            List.of("ReferralConfigurationService.resolveDefaultAttributionModel")
    ),

    // =========================================================================
    // CATEGORY D — OPERATIONAL CONTROLS
    // =========================================================================
    REFERRAL_MAINTENANCE_MODE(
            "referral.operations.maintenance_mode",
            "Referral Write Operations Maintenance Mode",
            "When true, temporarily pauses referral write operations (submissions and link generations) while keeping read-only views available.",
            ReferralConfigCategory.OPERATIONAL_CONTROLS,
            ReferralConfigValueType.BOOLEAN,
            "false",
            ReferralConfigScope.PLATFORM,
            true,
            false,
            true,
            true,
            null,
            null,
            List.of(),
            "Global operational safety switch. Company overrides cannot bypass active maintenance mode.",
            "Defaults to false.",
            List.of("ReferralConfigurationService.verifyReferralSubmissionAllowed", "ReferralConfigurationService.verifyReferralLinkCreationAllowed")
    ),

    SAFE_FALLBACK_POLICY(
            "referral.operations.safe_fallback_policy",
            "Configuration Safe Fallback Policy",
            "Defines fail-safe behavior when a configuration record is missing or unreadable: FAIL_CLOSED_SECURITY restricts security-sensitive flags while using catalogue defaults for standard settings.",
            ReferralConfigCategory.OPERATIONAL_CONTROLS,
            ReferralConfigValueType.ENUM,
            "FAIL_CLOSED_SECURITY",
            ReferralConfigScope.PLATFORM,
            false, // IMMUTABLE
            false,
            true,
            true,
            null,
            null,
            List.of("FAIL_CLOSED_SECURITY", "CATALOGUE_DEFAULT"),
            "Immutable safety policy ensuring security-sensitive settings never fail open.",
            "Always FAIL_CLOSED_SECURITY.",
            List.of("ReferralConfigurationService", "ReferralFeatureFlagService")
    ),

    // =========================================================================
    // CATEGORY E — FEATURE FLAGS
    // =========================================================================
    FEATURE_COMPANY_CAMPAIGNS(
            "referral.feature.company_campaigns",
            "Feature Flag: Company Referral Campaigns",
            "Enables creation and management of tenant-scoped referral campaigns.",
            ReferralConfigCategory.FEATURE_FLAGS,
            ReferralConfigValueType.BOOLEAN,
            "true",
            ReferralConfigScope.BOTH,
            true,
            true,
            false,
            true,
            null,
            null,
            List.of(),
            "If disabled globally at the PLATFORM scope, company overrides cannot activate campaign management.",
            "Defaults to true.",
            List.of("ReferralFeatureFlagService", "ReferralConfigurationService.verifyCampaignLimits")
    ),

    FEATURE_EXTERNAL_SOURCER_REFERRALS(
            "referral.feature.external_sourcer_referrals",
            "Feature Flag: External Sourcer & Community Referrals",
            "Enables controlled rollout of external sourcer referral submissions for authorized companies.",
            ReferralConfigCategory.FEATURE_FLAGS,
            ReferralConfigValueType.BOOLEAN,
            "false",
            ReferralConfigScope.BOTH,
            true,
            true,
            false,
            true,
            null,
            null,
            List.of(),
            "Disabled by default; must be enabled globally before a company override can activate external sourcers.",
            "Fails closed (false) when unset.",
            List.of("ReferralFeatureFlagService", "ReferralConfigurationService")
    ),

    FEATURE_BOUNTY_DISBURSEMENT_SETTLEMENT(
            "referral.feature.bounty_disbursement_settlement",
            "Feature Flag: Financial Bounty Disbursement & Escrow Settlement",
            "Controls financial bounty payout execution. Locked to false by mandatory platform restriction until Phase 6 escrow & payout modules are active.",
            ReferralConfigCategory.FEATURE_FLAGS,
            ReferralConfigValueType.BOOLEAN,
            "false",
            ReferralConfigScope.PLATFORM,
            false, // IMMUTABLE / LOCKED
            true,
            true,  // Mandatory platform security restriction
            true,
            null,
            null,
            List.of(),
            "Mandatory platform security lock matching REFERRAL_FINANCIAL_DISBURSE (deniedByDefault = true). Cannot be enabled or overridden in Phase 1.",
            "Always fails closed (false).",
            List.of("ReferralFeatureFlagService", "ReferralAuthorizationService")
    );

    private final String key;
    private final String displayName;
    private final String description;
    private final ReferralConfigCategory category;
    private final ReferralConfigValueType valueType;
    private final String defaultValue;
    private final ReferralConfigScope supportedScope;
    private final boolean editable;
    private final boolean featureFlag;
    private final boolean mandatorySecurityRestriction;
    private final boolean requiresConfirmation;
    private final BigDecimal minValue;
    private final BigDecimal maxValue;
    private final List<String> allowedValues;
    private final String securityImplications;
    private final String missingValueBehavior;
    private final List<String> applicationConsumers;

    public static Optional<ReferralConfigKey> fromKeyString(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        String trimmed = rawKey.trim();
        return Arrays.stream(values())
                .filter(k -> k.key.equalsIgnoreCase(trimmed) || k.name().equalsIgnoreCase(trimmed))
                .findFirst();
    }

    public boolean supportsPlatformScope() {
        return supportedScope == ReferralConfigScope.PLATFORM || supportedScope == ReferralConfigScope.BOTH;
    }

    public boolean supportsCompanyScope() {
        return supportedScope == ReferralConfigScope.COMPANY || supportedScope == ReferralConfigScope.BOTH;
    }
}

