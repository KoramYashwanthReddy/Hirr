package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationConfigResponse;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationFeatureFlagDto;
import com.hyrrapp.modules.recommendation.dto.config.UpdateRecommendationConfigRequest;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;

import java.util.List;

/**
 * Service contract managing effective recommendation engine configuration,
 * feature flag resolution, and tenant-level overrides.
 */
public interface RecommendationConfigService {

    /**
     * Resolves the effective recommendation configuration, evaluating
     * tenant overrides, persistent database records, and property defaults.
     */
    RecommendationConfigResponse getEffectiveConfig(UserPrincipal principal, Long companyId);

    /**
     * Updates global recommendation settings.
     * Restricted strictly to SUPER_ADMIN / ADMIN.
     */
    RecommendationConfigResponse updateGlobalConfig(UserPrincipal principal, UpdateRecommendationConfigRequest request);

    /**
     * Updates company-specific tenant recommendation settings.
     * Restricted to SUPER_ADMIN, COMPANY_OWNER, and COMPANY_ADMIN.
     */
    RecommendationConfigResponse updateTenantConfig(UserPrincipal principal, Long companyId, UpdateRecommendationConfigRequest request);

    /**
     * Fast check whether the master recommendation engine is active.
     */
    boolean isEngineEnabled(Long companyId);

    /**
     * Fast check whether a specific recommendation category is currently enabled.
     */
    boolean isCategoryEnabled(RecommendationCategory category, Long companyId);

    /**
     * Lists all recommendation feature flags with their current operational status and evaluation source.
     */
    List<RecommendationFeatureFlagDto> getAvailableFeatureFlags(UserPrincipal principal, Long companyId);
}
