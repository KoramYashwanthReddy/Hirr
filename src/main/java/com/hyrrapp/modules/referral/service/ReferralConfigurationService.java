package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralConfigCategory;
import org.springframework.data.domain.Page;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Central service contract for Module 08:
 * Referral Configuration Management & Feature Flag Framework.
 *
 * Provides configuration discovery, deterministic resolution (Mandatory Platform Restriction ->
 * Company Override -> Platform Default -> Safe Fallback), feature flag evaluation,
 * server-side validation, optimistic locking, bounded caching, audit integration,
 * and real referral operation enforcement.
 */
public interface ReferralConfigurationService {

    ReferralConfigurationOverviewDto getConfigurationOverview(Authentication authentication, Long companyId);

    List<ReferralConfigurationDefinitionDto> getConfigurationDefinitions(
            ReferralConfigCategory category,
            Boolean featureFlagsOnly
    );

    ReferralConfigurationDefinitionDto getConfigurationDefinition(String configKey);

    List<ReferralEffectiveConfigurationDto> getEffectiveConfigurations(
            Authentication authentication,
            Long companyId,
            ReferralConfigCategory category
    );

    ReferralEffectiveConfigurationDto getEffectiveConfiguration(
            Authentication authentication,
            String configKey,
            Long companyId
    );

    ReferralEffectiveConfigurationDto updateConfiguration(
            Authentication authentication,
            ReferralConfigurationUpdateRequest request
    );

    List<ReferralEffectiveConfigurationDto> batchUpdateConfigurations(
            Authentication authentication,
            ReferralConfigurationBatchUpdateRequest batchRequest
    );

    ReferralEffectiveConfigurationDto resetCompanyOverride(
            Authentication authentication,
            String configKey,
            Long companyId,
            String changeReason
    );

    List<ReferralFeatureFlagEvaluationDto> getFeatureFlags(
            Authentication authentication,
            Long companyId
    );

    ReferralFeatureFlagEvaluationDto evaluateFeatureFlag(
            Authentication authentication,
            String featureKey,
            Long companyId
    );

    Page<ReferralAuditEventDto> getConfigurationHistory(
            Authentication authentication,
            Long companyId,
            String configKey,
            int page,
            int size
    );

    void clearConfigurationCache();

    // =========================================================================
    // Real Application Integration Consumers (Phase M)
    // =========================================================================

    boolean isReferralSubsystemEnabled();

    boolean isMaintenanceModeActive();

    void verifyReferralSubmissionAllowed(Authentication authentication, Long companyId);

    void verifyReferralLinkCreationAllowed(Authentication authentication, Long companyId);

    void verifyCampaignLimits(
            Authentication authentication,
            Long companyId,
            int currentActiveCampaigns,
            int requestedDurationDays
    );

    int resolveDefaultLinkExpirationDays(Long companyId);

    String resolveDefaultAttributionModel(Long companyId);

    boolean isCandidateConsentRequired(Long companyId);

    boolean isCampaignDiscoveryEnabled(Long companyId);
}

