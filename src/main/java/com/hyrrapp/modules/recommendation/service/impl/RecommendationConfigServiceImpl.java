package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.config.RecommendationFeatureFlagKeys;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationConfigResponse;
import com.hyrrapp.modules.recommendation.dto.config.RecommendationFeatureFlagDto;
import com.hyrrapp.modules.recommendation.dto.config.UpdateRecommendationConfigRequest;
import com.hyrrapp.modules.recommendation.entity.RecommendationConfig;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationConfigRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationConfigServiceImpl implements RecommendationConfigService {

    private final RecommendationConfigProperties properties;
    private final RecommendationConfigRepository configRepository;
    private final RecommendationSecurityValidator securityValidator;
    private final ObjectProvider<FeatureEvaluationEngine> featureEvaluationEngineProvider;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public RecommendationConfigResponse getEffectiveConfig(UserPrincipal principal, Long companyId) {
        // If companyId is requested, verify tenant access unless super admin
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        }

        // 1. Look for tenant override in DB
        if (companyId != null) {
            Optional<RecommendationConfig> tenantConfig = configRepository.findByCompanyId(companyId);
            if (tenantConfig.isPresent()) {
                return mapToResponse(tenantConfig.get(), true, companyId);
            }
        }

        // 2. Look for global platform config in DB
        Optional<RecommendationConfig> globalConfig = configRepository.findGlobalConfig();
        if (globalConfig.isPresent()) {
            return mapToResponse(globalConfig.get(), false, companyId);
        }

        // 3. Fallback to properties defaults
        return mapPropertiesToResponse(companyId);
    }

    @Override
    @Transactional
    public RecommendationConfigResponse updateGlobalConfig(UserPrincipal principal, UpdateRecommendationConfigRequest request) {
        if (principal == null || (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN)) {
            throw new AccessDeniedException("Only platform administrators (ADMIN / SUPER_ADMIN) can modify global recommendation configuration");
        }
        if (request == null) {
            throw new IllegalArgumentException("Configuration request cannot be null");
        }

        RecommendationConfig config = configRepository.findGlobalConfig()
                .orElseGet(() -> RecommendationConfig.builder()
                        .companyId(null)
                        .build());

        applyRequestToEntity(request, config, principal.getEmail() != null ? principal.getEmail() : "admin-" + principal.getId());
        RecommendationConfig saved = configRepository.save(config);

        invalidateCache();
        log.info("Global recommendation configuration updated by {}", principal.getEmail());
        return mapToResponse(saved, false, null);
    }

    @Override
    @Transactional
    public RecommendationConfigResponse updateTenantConfig(UserPrincipal principal, Long companyId, UpdateRecommendationConfigRequest request) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID is required for tenant configuration updates");
        }
        securityValidator.assertCompanyTenantAccess(principal, companyId);

        if (request == null) {
            throw new IllegalArgumentException("Configuration request cannot be null");
        }

        RecommendationConfig config = configRepository.findByCompanyId(companyId)
                .orElseGet(() -> RecommendationConfig.builder()
                        .companyId(companyId)
                        .build());

        applyRequestToEntity(request, config, principal.getEmail() != null ? principal.getEmail() : "user-" + principal.getId());
        RecommendationConfig saved = configRepository.save(config);

        invalidateCache();
        log.info("Tenant recommendation configuration for company #{} updated by {}", companyId, principal.getEmail());
        return mapToResponse(saved, true, companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEngineEnabled(Long companyId) {
        // Feature flag takes precedence if evaluation engine is present
        FeatureEvaluationEngine engine = featureEvaluationEngineProvider.getIfAvailable();
        if (engine != null) {
            FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                    .featureKey(RecommendationFeatureFlagKeys.ENGINE_ENABLED)
                    .companyId(companyId)
                    .build();
            return engine.isEnabled(RecommendationFeatureFlagKeys.ENGINE_ENABLED, context);
        }

        // Database config check
        if (companyId != null) {
            Optional<RecommendationConfig> tenant = configRepository.findByCompanyId(companyId);
            if (tenant.isPresent()) {
                return Boolean.TRUE.equals(tenant.get().getEngineEnabled());
            }
        }

        Optional<RecommendationConfig> global = configRepository.findGlobalConfig();
        if (global.isPresent()) {
            return Boolean.TRUE.equals(global.get().getEngineEnabled());
        }

        return properties.isEngineEnabled();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isCategoryEnabled(RecommendationCategory category, Long companyId) {
        if (category == null) return false;
        if (!isEngineEnabled(companyId)) return false;

        // Feature flag evaluation
        FeatureEvaluationEngine engine = featureEvaluationEngineProvider.getIfAvailable();
        String flagKey = RecommendationFeatureFlagKeys.getFlagKeyForCategory(category);
        if (engine != null && flagKey != null) {
            FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                    .featureKey(flagKey)
                    .companyId(companyId)
                    .build();
            return engine.isEnabled(flagKey, context);
        }

        // Database config resolution
        if (companyId != null) {
            Optional<RecommendationConfig> tenant = configRepository.findByCompanyId(companyId);
            if (tenant.isPresent()) {
                return isCategoryEnabledInEntity(category, tenant.get());
            }
        }

        Optional<RecommendationConfig> global = configRepository.findGlobalConfig();
        if (global.isPresent()) {
            return isCategoryEnabledInEntity(category, global.get());
        }

        return isCategoryEnabledInProperties(category);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecommendationFeatureFlagDto> getAvailableFeatureFlags(UserPrincipal principal, Long companyId) {
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        }

        List<RecommendationFeatureFlagDto> flags = new ArrayList<>();
        FeatureEvaluationEngine engine = featureEvaluationEngineProvider.getIfAvailable();

        // Engine master switch
        flags.add(buildFlagDto(
                RecommendationFeatureFlagKeys.ENGINE_ENABLED,
                "Recommendation Engine Master Switch",
                "Global activation toggle controlling all recommendation pipelines",
                "CORE",
                isEngineEnabled(companyId),
                engine != null ? "FEATURE_FLAG_ENGINE" : "CONFIG_SERVICE",
                companyId != null && configRepository.existsByCompanyId(companyId)
        ));

        // Category switches
        for (RecommendationCategory cat : RecommendationCategory.values()) {
            String key = RecommendationFeatureFlagKeys.getFlagKeyForCategory(cat);
            if (key != null) {
                flags.add(buildFlagDto(
                        key,
                        cat.name() + " Recommendation Feed",
                        "Controls generation and rendering for category " + cat.name(),
                        cat.name(),
                        isCategoryEnabled(cat, companyId),
                        engine != null ? "FEATURE_FLAG_ENGINE" : "CONFIG_SERVICE",
                        companyId != null && configRepository.existsByCompanyId(companyId)
                ));
            }
        }

        return flags;
    }

    private void applyRequestToEntity(UpdateRecommendationConfigRequest req, RecommendationConfig entity, String actor) {
        if (req.getEngineEnabled() != null) entity.setEngineEnabled(req.getEngineEnabled());
        if (req.getJobsEnabled() != null) entity.setJobsEnabled(req.getJobsEnabled());
        if (req.getSimilarJobsEnabled() != null) entity.setSimilarJobsEnabled(req.getSimilarJobsEnabled());
        if (req.getCompaniesEnabled() != null) entity.setCompaniesEnabled(req.getCompaniesEnabled());
        if (req.getPeopleEnabled() != null) entity.setPeopleEnabled(req.getPeopleEnabled());
        if (req.getCandidatesEnabled() != null) entity.setCandidatesEnabled(req.getCandidatesEnabled());
        if (req.getSkillsEnabled() != null) entity.setSkillsEnabled(req.getSkillsEnabled());
        if (req.getCareerGrowthEnabled() != null) entity.setCareerGrowthEnabled(req.getCareerGrowthEnabled());
        if (req.getHiringActionsEnabled() != null) entity.setHiringActionsEnabled(req.getHiringActionsEnabled());
        if (req.getInterviewPrepEnabled() != null) entity.setInterviewPrepEnabled(req.getInterviewPrepEnabled());

        if (req.getDefaultPageSize() != null) entity.setDefaultPageSize(req.getDefaultPageSize());
        if (req.getMaxPageSize() != null) entity.setMaxPageSize(req.getMaxPageSize());
        if (req.getMinMatchScore() != null) entity.setMinMatchScore(req.getMinMatchScore());
        if (req.getCacheTtlMinutes() != null) entity.setCacheTtlMinutes(req.getCacheTtlMinutes());
        if (req.getRefreshIntervalHours() != null) entity.setRefreshIntervalHours(req.getRefreshIntervalHours());

        entity.setUpdatedBy(actor);
    }

    private RecommendationConfigResponse mapToResponse(RecommendationConfig entity, boolean isTenant, Long companyId) {
        Map<String, Boolean> states = new HashMap<>();
        for (RecommendationCategory cat : RecommendationCategory.values()) {
            states.put(cat.name(), isCategoryEnabledInEntity(cat, entity));
        }

        return RecommendationConfigResponse.builder()
                .companyId(companyId)
                .isTenantOverride(isTenant)
                .engineEnabled(Boolean.TRUE.equals(entity.getEngineEnabled()))
                .jobsEnabled(Boolean.TRUE.equals(entity.getJobsEnabled()))
                .similarJobsEnabled(Boolean.TRUE.equals(entity.getSimilarJobsEnabled()))
                .companiesEnabled(Boolean.TRUE.equals(entity.getCompaniesEnabled()))
                .peopleEnabled(Boolean.TRUE.equals(entity.getPeopleEnabled()))
                .candidatesEnabled(Boolean.TRUE.equals(entity.getCandidatesEnabled()))
                .skillsEnabled(Boolean.TRUE.equals(entity.getSkillsEnabled()))
                .careerGrowthEnabled(Boolean.TRUE.equals(entity.getCareerGrowthEnabled()))
                .hiringActionsEnabled(Boolean.TRUE.equals(entity.getHiringActionsEnabled()))
                .interviewPrepEnabled(Boolean.TRUE.equals(entity.getInterviewPrepEnabled()))
                .defaultPageSize(entity.getDefaultPageSize() != null ? entity.getDefaultPageSize() : properties.getDefaultPageSize())
                .maxPageSize(entity.getMaxPageSize() != null ? entity.getMaxPageSize() : properties.getMaxPageSize())
                .minMatchScore(entity.getMinMatchScore() != null ? entity.getMinMatchScore() : properties.getMinMatchScore())
                .cacheTtlMinutes(entity.getCacheTtlMinutes() != null ? entity.getCacheTtlMinutes() : properties.getCacheTtlMinutes())
                .refreshIntervalHours(entity.getRefreshIntervalHours() != null ? entity.getRefreshIntervalHours() : properties.getRefreshIntervalHours())
                .updatedBy(entity.getUpdatedBy())
                .updatedAt(entity.getUpdatedAt())
                .categoryFeatureFlagStates(states)
                .build();
    }

    private RecommendationConfigResponse mapPropertiesToResponse(Long companyId) {
        Map<String, Boolean> states = new HashMap<>();
        for (RecommendationCategory cat : RecommendationCategory.values()) {
            states.put(cat.name(), isCategoryEnabledInProperties(cat));
        }

        return RecommendationConfigResponse.builder()
                .companyId(companyId)
                .isTenantOverride(false)
                .engineEnabled(properties.isEngineEnabled())
                .jobsEnabled(properties.isJobsEnabled())
                .similarJobsEnabled(properties.isSimilarJobsEnabled())
                .companiesEnabled(properties.isCompaniesEnabled())
                .peopleEnabled(properties.isPeopleEnabled())
                .candidatesEnabled(properties.isCandidatesEnabled())
                .skillsEnabled(properties.isSkillsEnabled())
                .careerGrowthEnabled(properties.isCareerGrowthEnabled())
                .hiringActionsEnabled(properties.isHiringActionsEnabled())
                .interviewPrepEnabled(properties.isInterviewPrepEnabled())
                .defaultPageSize(properties.getDefaultPageSize())
                .maxPageSize(properties.getMaxPageSize())
                .minMatchScore(properties.getMinMatchScore())
                .cacheTtlMinutes(properties.getCacheTtlMinutes())
                .refreshIntervalHours(properties.getRefreshIntervalHours())
                .updatedBy("SPRING_BOOT_PROPERTIES")
                .updatedAt(LocalDateTime.now())
                .categoryFeatureFlagStates(states)
                .build();
    }

    private boolean isCategoryEnabledInEntity(RecommendationCategory category, RecommendationConfig entity) {
        return switch (category) {
            case JOBS -> Boolean.TRUE.equals(entity.getJobsEnabled());
            case SIMILAR_JOBS -> Boolean.TRUE.equals(entity.getSimilarJobsEnabled());
            case COMPANIES -> Boolean.TRUE.equals(entity.getCompaniesEnabled());
            case PEOPLE -> Boolean.TRUE.equals(entity.getPeopleEnabled());
            case CANDIDATES -> Boolean.TRUE.equals(entity.getCandidatesEnabled());
            case SKILLS -> Boolean.TRUE.equals(entity.getSkillsEnabled());
            case CAREER_GROWTH -> Boolean.TRUE.equals(entity.getCareerGrowthEnabled());
            case HIRING_ACTIONS -> Boolean.TRUE.equals(entity.getHiringActionsEnabled());
            case INTERVIEW_PREPARATION -> Boolean.TRUE.equals(entity.getInterviewPrepEnabled());
        };
    }

    private boolean isCategoryEnabledInProperties(RecommendationCategory category) {
        return switch (category) {
            case JOBS -> properties.isJobsEnabled();
            case SIMILAR_JOBS -> properties.isSimilarJobsEnabled();
            case COMPANIES -> properties.isCompaniesEnabled();
            case PEOPLE -> properties.isPeopleEnabled();
            case CANDIDATES -> properties.isCandidatesEnabled();
            case SKILLS -> properties.isSkillsEnabled();
            case CAREER_GROWTH -> properties.isCareerGrowthEnabled();
            case HIRING_ACTIONS -> properties.isHiringActionsEnabled();
            case INTERVIEW_PREPARATION -> properties.isInterviewPrepEnabled();
        };
    }

    private RecommendationFeatureFlagDto buildFlagDto(
            String key,
            String name,
            String desc,
            String category,
            boolean enabled,
            String source,
            boolean isOverridden) {

        return RecommendationFeatureFlagDto.builder()
                .flagKey(key)
                .name(name)
                .description(desc)
                .category(category)
                .enabled(enabled)
                .source(source)
                .isOverridden(isOverridden)
                .build();
    }

    private void invalidateCache() {
        CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null) {
            cacheService.invalidateSuperAdminDashboard();
        }
    }
}
