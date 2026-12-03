package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralConfigurationEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralConfigurationRepository;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralConfigurationService;
import com.hyrrapp.modules.referral.service.ReferralConfigurationValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative implementation of Module 08:
 * Referral Configuration Management & Feature Flag Framework.
 */
@Slf4j
@Service
public class ReferralConfigurationServiceImpl implements ReferralConfigurationService {

    private static final long CACHE_TTL_MILLIS = 60_000L;
    private static final int MAX_CACHE_ENTRIES = 5_000;

    private static final List<String> CONFIG_PRECEDENCE_ORDER = List.of(
            "1. Mandatory Platform Security & Operational Restrictions (Cannot be bypassed by company overrides)",
            "2. Authorized Company-Scoped Override (COMPANY scope for target company_id, where supported)",
            "3. Persisted Platform Configuration (PLATFORM scope default override)",
            "4. Canonical Catalogue Default & Fail-Closed Security Fallback"
    );

    private static final List<String> FEATURE_FLAG_PRECEDENCE_ORDER = List.of(
            "1. Mandatory Platform Security Lock (e.g., referral.subsystem.enabled=false or financial disbursement lock)",
            "2. Global Platform Feature Flag State (If global flag is disabled, company overrides cannot bypass it)",
            "3. Authorized Company Feature Flag Override (COMPANY scope for target company_id)",
            "4. Canonical Catalogue Default State (Security-sensitive flags default to false)"
    );

    private static final List<String> CACHE_AND_FAILURE_POLICIES = List.of(
            "Bounded Tenant-Partitioned Cache: Immutable snapshots keyed by PLATFORM:<key> and COMPANY:<companyId>:<key> prevent cross-tenant cache leakage.",
            "Immediate Write Invalidation: Every update, batch update, or company override reset evicts affected cache keys synchronously.",
            "Optimistic Concurrency Control: @Version and expectedVersion checks reject stale concurrent updates with HTTP 409 Conflict.",
            "Fail-Closed Database Fallback: If persistence is unreachable, security-sensitive settings default to restrictive states while standard settings use catalogue defaults."
    );

    private record CachedConfigEntry(
            String value,
            Long version,
            String changeReason,
            String updatedByDisplay,
            LocalDateTime updatedAt,
            boolean presentInDb,
            long expiresAtMillis
    ) {
        boolean isExpired() {
            return System.currentTimeMillis() > expiresAtMillis;
        }
    }

    private final Map<String, CachedConfigEntry> configCache = new ConcurrentHashMap<>();

    private final ReferralConfigurationRepository configRepository;
    private final ReferralConfigurationValidator validator;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralAuditService auditService;

    @Autowired
    public ReferralConfigurationServiceImpl(
            ReferralConfigurationRepository configRepository,
            ReferralConfigurationValidator validator,
            ReferralAuthorizationService authorizationService,
            @Autowired(required = false) ReferralAuditService auditService) {
        this.configRepository = configRepository;
        this.validator = validator;
        this.authorizationService = authorizationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralConfigurationOverviewDto getConfigurationOverview(Authentication authentication, Long companyId) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = companyId;
        if (!isPlatformAdmin) {
            if (effectiveCompanyId == null) {
                effectiveCompanyId = TenantContextHolder.getTenantId();
            }
            if (effectiveCompanyId != null) {
                verifyCompanyConfigReadAccess(authentication, effectiveCompanyId);
            }
        }

        int totalDefs = ReferralConfigKey.values().length;
        int totalFlags = (int) Arrays.stream(ReferralConfigKey.values()).filter(ReferralConfigKey::isFeatureFlag).count();
        int immutableCount = (int) Arrays.stream(ReferralConfigKey.values()).filter(k -> !k.isEditable()).count();

        Map<String, Integer> byCategory = new LinkedHashMap<>();
        for (ReferralConfigCategory cat : ReferralConfigCategory.values()) {
            int count = (int) Arrays.stream(ReferralConfigKey.values()).filter(k -> k.getCategory() == cat).count();
            byCategory.put(cat.name(), count);
        }

        long platformOverridesCount = 0L;
        long companyOverridesCount = 0L;
        try {
            platformOverridesCount = configRepository.findByConfigScopeAndCompanyIdIsNullOrderByConfigKeyAsc(ReferralConfigScope.PLATFORM).size();
            if (effectiveCompanyId != null) {
                companyOverridesCount = configRepository.findByConfigScopeAndCompanyIdOrderByConfigKeyAsc(ReferralConfigScope.COMPANY, effectiveCompanyId).size();
            }
        } catch (Exception ex) {
            log.debug("Configuration overview repository count fallback: {}", ex.getMessage());
        }

        return ReferralConfigurationOverviewDto.builder()
                .moduleId("MOD-08")
                .moduleName("Referral Configuration Management & Feature Flag Framework")
                .status("OPERATIONAL")
                .totalDefinitions(totalDefs)
                .totalCategories(ReferralConfigCategory.values().length)
                .totalFeatureFlags(totalFlags)
                .immutableSettingsCount(immutableCount)
                .persistedPlatformOverridesCount(platformOverridesCount)
                .activeCompanyOverridesCount(companyOverridesCount)
                .scopedCompanyId(effectiveCompanyId)
                .referralSubsystemEnabled(isReferralSubsystemEnabled())
                .maintenanceModeActive(isMaintenanceModeActive())
                .cacheConsistencyActive(true)
                .optimisticLockingEnforced(true)
                .auditIntegrationActive(true)
                .definitionsByCategory(byCategory)
                .precedenceOrder(CONFIG_PRECEDENCE_ORDER)
                .featureFlagPrecedenceOrder(FEATURE_FLAG_PRECEDENCE_ORDER)
                .cacheAndFailurePolicies(CACHE_AND_FAILURE_POLICIES)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<ReferralConfigurationDefinitionDto> getConfigurationDefinitions(
            ReferralConfigCategory category,
            Boolean featureFlagsOnly) {
        return Arrays.stream(ReferralConfigKey.values())
                .filter(k -> category == null || k.getCategory() == category)
                .filter(k -> featureFlagsOnly == null || !featureFlagsOnly || k.isFeatureFlag())
                .map(this::toDefinitionDto)
                .toList();
    }

    @Override
    public ReferralConfigurationDefinitionDto getConfigurationDefinition(String configKey) {
        ReferralConfigKey key = validator.resolveKeyOrThrow(configKey);
        return toDefinitionDto(key);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralEffectiveConfigurationDto> getEffectiveConfigurations(
            Authentication authentication,
            Long companyId,
            ReferralConfigCategory category) {
        Long resolvedCompanyId = resolveAuthorizedReadCompanyId(authentication, companyId);

        return Arrays.stream(ReferralConfigKey.values())
                .filter(k -> category == null || k.getCategory() == category)
                .map(k -> resolveEffectiveSettingInternal(k, resolvedCompanyId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralEffectiveConfigurationDto getEffectiveConfiguration(
            Authentication authentication,
            String configKey,
            Long companyId) {
        ReferralConfigKey key = validator.resolveKeyOrThrow(configKey);
        Long resolvedCompanyId = resolveAuthorizedReadCompanyId(authentication, companyId);
        return resolveEffectiveSettingInternal(key, resolvedCompanyId);
    }

    @Override
    @Transactional
    public ReferralEffectiveConfigurationDto updateConfiguration(
            Authentication authentication,
            ReferralConfigurationUpdateRequest request) {
        if (request == null) {
            throw new ReferralValidationException("Update request payload is required", Map.of("request", "Must not be null"));
        }

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        ReferralConfigKey key = validator.resolveKeyOrThrow(request.getConfigKey());

        // 1. Verify mutability (reject immutable security settings immediately)
        try {
            validator.validateMutability(key);
        } catch (ReferralAccessDeniedException ex) {
            recordAuditEventIfAvailable(
                    authentication,
                    ReferralAuditEventType.REFERRAL_OPERATION_REJECTED,
                    key,
                    request.getCompanyId(),
                    ReferralAuditOutcome.REJECTED,
                    "Blocked attempt to modify immutable referral configuration '" + key.getKey() + "'",
                    null,
                    null,
                    request.getChangeReason()
            );
            throw ex;
        }

        // 2. Validate and normalize target scope (PLATFORM vs COMPANY)
        ReferralConfigScope targetScope = validator.validateAndNormalizeScope(key, request.getScope(), request.getCompanyId());

        // 3. Enforce role-based authorization & tenant isolation
        enforceUpdateAuthorization(authentication, key, targetScope, request.getCompanyId());

        // 4. Validate and normalize value
        String normalizedValue = validator.validateAndNormalizeValue(key, request.getValue());

        // 5. Validate cross-setting constraints (e.g., min_campaign_duration_days <= max_campaign_duration_days)
        validateDurationCrossConstraintSingle(key, normalizedValue, request.getCompanyId());

        // 6. Persist with optimistic concurrency control
        return persistConfigurationChange(
                authentication,
                principal,
                key,
                targetScope,
                request.getCompanyId(),
                normalizedValue,
                request.getExpectedVersion(),
                request.getChangeReason()
        );
    }

    @Override
    @Transactional
    public List<ReferralEffectiveConfigurationDto> batchUpdateConfigurations(
            Authentication authentication,
            ReferralConfigurationBatchUpdateRequest batchRequest) {
        if (batchRequest == null || batchRequest.getUpdates() == null || batchRequest.getUpdates().isEmpty()) {
            throw new ReferralValidationException(
                    "Batch update request must contain at least one configuration item.",
                    Map.of("updates", "Must not be empty")
            );
        }

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long defaultCompanyId = batchRequest.getCompanyId();
        String defaultScope = batchRequest.getScope();

        // Pre-validate all items and collect proposed values for cross-setting validation
        Integer proposedMinDuration = null;
        Integer proposedMaxDuration = null;
        Long durationScopeCompanyId = defaultCompanyId;

        record ValidatedItem(
                ReferralConfigKey key,
                ReferralConfigScope targetScope,
                Long companyId,
                String normalizedValue,
                Long expectedVersion,
                String reason
        ) {}

        List<ValidatedItem> validatedItems = new ArrayList<>();

        for (ReferralConfigurationUpdateRequest item : batchRequest.getUpdates()) {
            ReferralConfigKey key = validator.resolveKeyOrThrow(item.getConfigKey());
            validator.validateMutability(key);

            Long effectiveCompanyId = item.getCompanyId() != null ? item.getCompanyId() : defaultCompanyId;
            String effectiveScopeStr = item.getScope() != null && !item.getScope().isBlank() ? item.getScope() : defaultScope;

            ReferralConfigScope targetScope = validator.validateAndNormalizeScope(key, effectiveScopeStr, effectiveCompanyId);
            enforceUpdateAuthorization(authentication, key, targetScope, effectiveCompanyId);

            String normalizedValue = validator.validateAndNormalizeValue(key, item.getValue());
            String reason = item.getChangeReason() != null && !item.getChangeReason().isBlank()
                    ? item.getChangeReason()
                    : batchRequest.getChangeReason();

            if (key == ReferralConfigKey.MIN_CAMPAIGN_DURATION_DAYS) {
                proposedMinDuration = Integer.parseInt(normalizedValue);
                durationScopeCompanyId = effectiveCompanyId;
            } else if (key == ReferralConfigKey.MAX_CAMPAIGN_DURATION_DAYS) {
                proposedMaxDuration = Integer.parseInt(normalizedValue);
                durationScopeCompanyId = effectiveCompanyId;
            }

            validatedItems.add(new ValidatedItem(
                    key,
                    targetScope,
                    effectiveCompanyId,
                    normalizedValue,
                    item.getExpectedVersion(),
                    reason
            ));
        }

        // Cross-setting validation across the batch
        if (proposedMinDuration != null || proposedMaxDuration != null) {
            int minVal = proposedMinDuration != null
                    ? proposedMinDuration
                    : Integer.parseInt(resolveEffectiveSettingInternal(ReferralConfigKey.MIN_CAMPAIGN_DURATION_DAYS, durationScopeCompanyId).getEffectiveValue());
            int maxVal = proposedMaxDuration != null
                    ? proposedMaxDuration
                    : Integer.parseInt(resolveEffectiveSettingInternal(ReferralConfigKey.MAX_CAMPAIGN_DURATION_DAYS, durationScopeCompanyId).getEffectiveValue());
            validator.validateCrossSettingConstraints(minVal, maxVal);
        }

        // Apply all validated items atomically in the same transaction
        List<ReferralEffectiveConfigurationDto> results = new ArrayList<>();
        for (ValidatedItem item : validatedItems) {
            results.add(persistConfigurationChange(
                    authentication,
                    principal,
                    item.key(),
                    item.targetScope(),
                    item.companyId(),
                    item.normalizedValue(),
                    item.expectedVersion(),
                    item.reason()
            ));
        }
        return results;
    }

    @Override
    @Transactional
    public ReferralEffectiveConfigurationDto resetCompanyOverride(
            Authentication authentication,
            String configKey,
            Long companyId,
            String changeReason) {
        extractPrincipalOrThrow(authentication);
        ReferralConfigKey key = validator.resolveKeyOrThrow(configKey);

        if (companyId == null || companyId <= 0) {
            throw new ReferralValidationException(
                    "A valid positive companyId is required to reset a company override.",
                    Map.of("companyId", "Must be a positive company identifier.")
            );
        }

        enforceUpdateAuthorization(authentication, key, ReferralConfigScope.COMPANY, companyId);

        Optional<ReferralConfigurationEntity> existingOpt = configRepository.findByConfigKeyAndConfigScopeAndCompanyId(
                key.getKey(), ReferralConfigScope.COMPANY, companyId);

        if (existingOpt.isPresent()) {
            ReferralConfigurationEntity existing = existingOpt.get();
            Map<String, Object> prevState = Map.of(
                    "configKey", key.getKey(),
                    "scope", "COMPANY",
                    "companyId", companyId,
                    "status", existing.getConfigValue(),
                    "version", existing.getVersion()
            );

            configRepository.delete(existing);
            evictCache(key.getKey(), companyId);

            ReferralEffectiveConfigurationDto inherited = resolveEffectiveSettingInternal(key, companyId);
            Map<String, Object> nextState = Map.of(
                    "configKey", key.getKey(),
                    "scope", "PLATFORM_INHERITED",
                    "companyId", companyId,
                    "status", inherited.getEffectiveValue()
            );

            recordAuditEventIfAvailable(
                    authentication,
                    ReferralAuditEventType.REFERRAL_POLICY_UPDATED,
                    key,
                    companyId,
                    ReferralAuditOutcome.SUCCESS,
                    "Reset company override for '" + key.getKey() + "' in company #" + companyId
                            + "; now inherits platform value '" + inherited.getEffectiveValue() + "'",
                    prevState,
                    nextState,
                    changeReason != null ? changeReason : "Reset company override to platform default"
            );
            return inherited;
        }

        return resolveEffectiveSettingInternal(key, companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralFeatureFlagEvaluationDto> getFeatureFlags(
            Authentication authentication,
            Long companyId) {
        Long resolvedCompanyId = resolveAuthorizedReadCompanyId(authentication, companyId);

        return Arrays.stream(ReferralConfigKey.values())
                .filter(ReferralConfigKey::isFeatureFlag)
                .map(k -> evaluateFeatureFlagInternal(k, resolvedCompanyId))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralFeatureFlagEvaluationDto evaluateFeatureFlag(
            Authentication authentication,
            String featureKey,
            Long companyId) {
        ReferralConfigKey key = validator.resolveKeyOrThrow(featureKey);
        if (!key.isFeatureFlag() && key.getValueType() != ReferralConfigValueType.BOOLEAN) {
            throw new ReferralValidationException(
                    "Configuration key '" + key.getKey() + "' is not a boolean feature flag.",
                    Map.of("featureKey", "Specify a boolean feature flag key.")
            );
        }
        Long resolvedCompanyId = resolveAuthorizedReadCompanyId(authentication, companyId);
        return evaluateFeatureFlagInternal(key, resolvedCompanyId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralAuditEventDto> getConfigurationHistory(
            Authentication authentication,
            Long companyId,
            String configKey,
            int page,
            int size) {
        if (auditService == null) {
            return new PageImpl<>(List.of(), PageRequest.of(Math.max(0, page), Math.max(1, size)), 0);
        }

        ReferralAuditSearchRequest searchReq = ReferralAuditSearchRequest.builder()
                .companyId(companyId)
                .category(ReferralAuditEventCategory.CAMPAIGN_AND_POLICY)
                .eventType(ReferralAuditEventType.REFERRAL_POLICY_UPDATED)
                .page(Math.max(0, page))
                .size(Math.min(100, Math.max(1, size)))
                .build();

        Page<ReferralAuditEventDto> auditPage = auditService.searchAdminAuditHistory(authentication, searchReq);
        if (configKey == null || configKey.isBlank()) {
            return auditPage;
        }

        String filterKey = configKey.trim().toLowerCase();
        List<ReferralAuditEventDto> filtered = auditPage.getContent().stream()
                .filter(evt -> (evt.getChangeSummary() != null && evt.getChangeSummary().toLowerCase().contains(filterKey))
                        || (evt.getResultingStateSnapshot() != null && evt.getResultingStateSnapshot().toLowerCase().contains(filterKey)))
                .toList();

        return new PageImpl<>(filtered, PageRequest.of(Math.max(0, page), Math.max(1, size)), filtered.size());
    }

    @Override
    public void clearConfigurationCache() {
        configCache.clear();
    }

    // =========================================================================
    // Real Application Integration Consumers (Phase M)
    // =========================================================================

    @Override
    public boolean isReferralSubsystemEnabled() {
        ReferralEffectiveConfigurationDto dto = resolveEffectiveSettingInternal(ReferralConfigKey.REFERRAL_SUBSYSTEM_ENABLED, null);
        return Boolean.parseBoolean(dto.getEffectiveValue());
    }

    @Override
    public boolean isMaintenanceModeActive() {
        ReferralEffectiveConfigurationDto dto = resolveEffectiveSettingInternal(ReferralConfigKey.REFERRAL_MAINTENANCE_MODE, null);
        return Boolean.parseBoolean(dto.getEffectiveValue());
    }

    @Override
    public void verifyReferralSubmissionAllowed(Authentication authentication, Long companyId) {
        if (!isReferralSubsystemEnabled()) {
            recordOperationRejected(authentication, companyId, "Referral submission blocked: global referral subsystem is disabled");
            throw new ReferralDomainException(
                    "REF-CFG-001",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "The referral subsystem is currently disabled at the platform level."
            );
        }
        if (isMaintenanceModeActive()) {
            recordOperationRejected(authentication, companyId, "Referral submission blocked: referral maintenance mode is active");
            throw new ReferralDomainException(
                    "REF-CFG-002",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Referral write operations are temporarily paused for scheduled maintenance."
            );
        }
        ReferralEffectiveConfigurationDto subConfig = resolveEffectiveSettingInternal(ReferralConfigKey.REFERRAL_SUBMISSION_ENABLED, companyId);
        if (!Boolean.parseBoolean(subConfig.getEffectiveValue())) {
            recordOperationRejected(authentication, companyId, "Referral submission blocked by effective configuration (" + subConfig.getEffectiveScope() + ")");
            throw new ReferralDomainException(
                    "REF-CFG-003",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Candidate referral submissions are currently disabled (" + subConfig.getResolutionReason() + ")."
            );
        }
    }

    @Override
    public void verifyReferralLinkCreationAllowed(Authentication authentication, Long companyId) {
        if (!isReferralSubsystemEnabled()) {
            recordOperationRejected(authentication, companyId, "Referral link generation blocked: global referral subsystem is disabled");
            throw new ReferralDomainException(
                    "REF-CFG-001",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "The referral subsystem is currently disabled at the platform level."
            );
        }
        if (isMaintenanceModeActive()) {
            recordOperationRejected(authentication, companyId, "Referral link generation blocked: referral maintenance mode is active");
            throw new ReferralDomainException(
                    "REF-CFG-002",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Referral write operations are temporarily paused for scheduled maintenance."
            );
        }
        ReferralEffectiveConfigurationDto linkConfig = resolveEffectiveSettingInternal(ReferralConfigKey.REFERRAL_LINK_CREATION_ENABLED, companyId);
        if (!Boolean.parseBoolean(linkConfig.getEffectiveValue())) {
            recordOperationRejected(authentication, companyId, "Referral link generation blocked by effective configuration (" + linkConfig.getEffectiveScope() + ")");
            throw new ReferralDomainException(
                    "REF-CFG-004",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Referral link generation is currently disabled (" + linkConfig.getResolutionReason() + ")."
            );
        }
    }

    @Override
    public void verifyCampaignLimits(
            Authentication authentication,
            Long companyId,
            int currentActiveCampaigns,
            int requestedDurationDays) {
        if (!isReferralSubsystemEnabled()) {
            throw new ReferralDomainException(
                    "REF-CFG-001",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "The referral subsystem is currently disabled at the platform level."
            );
        }
        ReferralFeatureFlagEvaluationDto campaignFlag = evaluateFeatureFlagInternal(ReferralConfigKey.FEATURE_COMPANY_CAMPAIGNS, companyId);
        if (!campaignFlag.isEnabled()) {
            throw new ReferralDomainException(
                    "REF-CFG-005",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Company referral campaigns feature flag is disabled (" + campaignFlag.getEvaluationReason() + ")."
            );
        }

        int maxCampaigns = Integer.parseInt(
                resolveEffectiveSettingInternal(ReferralConfigKey.MAX_ACTIVE_CAMPAIGNS_PER_COMPANY, companyId).getEffectiveValue());
        if (currentActiveCampaigns >= maxCampaigns) {
            throw new ReferralDomainException(
                    "REF-CFG-006",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Company has reached the maximum permitted active referral campaigns (" + maxCampaigns + ")."
            );
        }

        int minDuration = Integer.parseInt(
                resolveEffectiveSettingInternal(ReferralConfigKey.MIN_CAMPAIGN_DURATION_DAYS, companyId).getEffectiveValue());
        int maxDuration = Integer.parseInt(
                resolveEffectiveSettingInternal(ReferralConfigKey.MAX_CAMPAIGN_DURATION_DAYS, companyId).getEffectiveValue());

        if (requestedDurationDays < minDuration || requestedDurationDays > maxDuration) {
            throw new ReferralValidationException(
                    "Requested campaign duration (" + requestedDurationDays + " days) is outside permitted bounds ["
                            + minDuration + ", " + maxDuration + "] days.",
                    Map.of("durationDays", "Must be between " + minDuration + " and " + maxDuration + " days.")
            );
        }
    }

    @Override
    public int resolveDefaultLinkExpirationDays(Long companyId) {
        return Integer.parseInt(
                resolveEffectiveSettingInternal(ReferralConfigKey.REFERRAL_LINK_EXPIRATION_DAYS, companyId).getEffectiveValue());
    }

    @Override
    public String resolveDefaultAttributionModel(Long companyId) {
        return resolveEffectiveSettingInternal(ReferralConfigKey.DEFAULT_ATTRIBUTION_MODEL, companyId).getEffectiveValue();
    }

    @Override
    public boolean isCandidateConsentRequired(Long companyId) {
        return Boolean.parseBoolean(
                resolveEffectiveSettingInternal(ReferralConfigKey.REQUIRE_CANDIDATE_CONSENT, companyId).getEffectiveValue());
    }

    @Override
    public boolean isCampaignDiscoveryEnabled(Long companyId) {
        if (!isReferralSubsystemEnabled()) {
            return false;
        }
        return Boolean.parseBoolean(
                resolveEffectiveSettingInternal(ReferralConfigKey.REFERRAL_CAMPAIGN_DISCOVERY_ENABLED, companyId).getEffectiveValue());
    }

    // =========================================================================
    // Internal Resolution, Caching, Persistence & Authorization Helpers
    // =========================================================================

    private ReferralEffectiveConfigurationDto resolveEffectiveSettingInternal(ReferralConfigKey key, Long companyId) {
        // 1. Mandatory immutable security settings always resolve to their locked default value
        if (!key.isEditable() && key.isMandatorySecurityRestriction()) {
            return ReferralEffectiveConfigurationDto.builder()
                    .configKey(key.getKey())
                    .displayName(key.getDisplayName())
                    .description(key.getDescription())
                    .category(key.getCategory().name())
                    .valueType(key.getValueType().name())
                    .supportedScope(key.getSupportedScope().name())
                    .effectiveScope("MANDATORY_PLATFORM_RESTRICTION")
                    .companyId(companyId)
                    .effectiveValue(key.getDefaultValue())
                    .platformValue(key.getDefaultValue())
                    .companyOverrideValue(null)
                    .defaultValue(key.getDefaultValue())
                    .overriddenAtCompany(false)
                    .overriddenAtPlatform(false)
                    .inherited(true)
                    .editable(false)
                    .featureFlag(key.isFeatureFlag())
                    .mandatorySecurityRestriction(true)
                    .requiresConfirmation(key.isRequiresConfirmation())
                    .minValue(key.getMinValue())
                    .maxValue(key.getMaxValue())
                    .allowedValues(key.getAllowedValues())
                    .version(1L)
                    .resolutionReason("Locked by mandatory platform security invariant")
                    .build();
        }

        CachedConfigEntry platformEntry = getCachedOrFetch(key, ReferralConfigScope.PLATFORM, null);
        String platformVal = platformEntry.presentInDb() ? platformEntry.value() : key.getDefaultValue();

        CachedConfigEntry companyEntry = null;
        if (companyId != null && key.supportsCompanyScope()) {
            companyEntry = getCachedOrFetch(key, ReferralConfigScope.COMPANY, companyId);
        }

        String companyVal = (companyEntry != null && companyEntry.presentInDb()) ? companyEntry.value() : null;

        // 2. Check if a global platform boolean restriction disables this capability
        boolean blockedByGlobalDisable = key.getValueType() == ReferralConfigValueType.BOOLEAN
                && "false".equalsIgnoreCase(platformVal)
                && (key.isFeatureFlag()
                    || key == ReferralConfigKey.REFERRAL_LINK_CREATION_ENABLED
                    || key == ReferralConfigKey.REFERRAL_SUBMISSION_ENABLED
                    || key == ReferralConfigKey.REFERRAL_CAMPAIGN_DISCOVERY_ENABLED);

        String effectiveVal;
        String effectiveScope;
        String resolutionReason;
        Long version;
        String changeReason;
        String updatedBy;
        LocalDateTime updatedAt;
        boolean inherited;

        if (blockedByGlobalDisable && "true".equalsIgnoreCase(companyVal)) {
            effectiveVal = "false";
            effectiveScope = "PLATFORM_RESTRICTION_OVERRIDE";
            resolutionReason = "Disabled globally at PLATFORM scope; company override cannot bypass global disable";
            version = platformEntry.version();
            changeReason = platformEntry.changeReason();
            updatedBy = platformEntry.updatedByDisplay();
            updatedAt = platformEntry.updatedAt();
            inherited = true;
        } else if (companyVal != null) {
            effectiveVal = companyVal;
            effectiveScope = "COMPANY";
            resolutionReason = "Active COMPANY override for company #" + companyId;
            version = companyEntry.version();
            changeReason = companyEntry.changeReason();
            updatedBy = companyEntry.updatedByDisplay();
            updatedAt = companyEntry.updatedAt();
            inherited = false;
        } else if (platformEntry.presentInDb()) {
            effectiveVal = platformVal;
            effectiveScope = "PLATFORM";
            resolutionReason = "Inherited from persisted PLATFORM configuration";
            version = platformEntry.version();
            changeReason = platformEntry.changeReason();
            updatedBy = platformEntry.updatedByDisplay();
            updatedAt = platformEntry.updatedAt();
            inherited = true;
        } else {
            effectiveVal = key.getDefaultValue();
            effectiveScope = "DEFAULT";
            resolutionReason = "Inherited from canonical catalogue default";
            version = 1L;
            changeReason = null;
            updatedBy = "SYSTEM_CATALOGUE";
            updatedAt = null;
            inherited = true;
        }

        return ReferralEffectiveConfigurationDto.builder()
                .configKey(key.getKey())
                .displayName(key.getDisplayName())
                .description(key.getDescription())
                .category(key.getCategory().name())
                .valueType(key.getValueType().name())
                .supportedScope(key.getSupportedScope().name())
                .effectiveScope(effectiveScope)
                .companyId(companyId)
                .effectiveValue(effectiveVal)
                .platformValue(platformVal)
                .companyOverrideValue(companyVal)
                .defaultValue(key.getDefaultValue())
                .overriddenAtCompany(companyVal != null)
                .overriddenAtPlatform(platformEntry.presentInDb())
                .inherited(inherited)
                .editable(key.isEditable())
                .featureFlag(key.isFeatureFlag())
                .mandatorySecurityRestriction(key.isMandatorySecurityRestriction())
                .requiresConfirmation(key.isRequiresConfirmation())
                .minValue(key.getMinValue())
                .maxValue(key.getMaxValue())
                .allowedValues(key.getAllowedValues())
                .version(version)
                .resolutionReason(resolutionReason)
                .changeReason(changeReason)
                .updatedByDisplay(updatedBy)
                .updatedAt(updatedAt)
                .build();
    }

    private ReferralFeatureFlagEvaluationDto evaluateFeatureFlagInternal(ReferralConfigKey key, Long companyId) {
        boolean defaultEnabled = Boolean.parseBoolean(key.getDefaultValue());

        // 1. Check mandatory platform security lock on the flag itself
        if (!key.isEditable() && key.isMandatorySecurityRestriction()) {
            return ReferralFeatureFlagEvaluationDto.builder()
                    .featureKey(key.getKey())
                    .displayName(key.getDisplayName())
                    .description(key.getDescription())
                    .companyId(companyId)
                    .enabled(defaultEnabled)
                    .globalEnabled(defaultEnabled)
                    .companyOverrideEnabled(null)
                    .defaultEnabled(defaultEnabled)
                    .editable(false)
                    .supportsCompanyOverride(false)
                    .lockedByMandatoryRestriction(true)
                    .requiresConfirmation(key.isRequiresConfirmation())
                    .effectiveScope("MANDATORY_PLATFORM_RESTRICTION")
                    .evaluationReason("Locked by mandatory platform security restriction (cannot be enabled or overridden)")
                    .version(1L)
                    .updatedByDisplay("SYSTEM_SECURITY_LOCK")
                    .build();
        }

        // 2. Check master referral subsystem switch
        boolean subsystemActive = isReferralSubsystemEnabled();

        CachedConfigEntry platformEntry = getCachedOrFetch(key, ReferralConfigScope.PLATFORM, null);
        boolean globalEnabled = platformEntry.presentInDb()
                ? Boolean.parseBoolean(platformEntry.value())
                : defaultEnabled;

        CachedConfigEntry companyEntry = null;
        if (companyId != null && key.supportsCompanyScope()) {
            companyEntry = getCachedOrFetch(key, ReferralConfigScope.COMPANY, companyId);
        }
        Boolean companyOverride = (companyEntry != null && companyEntry.presentInDb())
                ? Boolean.parseBoolean(companyEntry.value())
                : null;

        boolean effectiveEnabled;
        String effectiveScope;
        String evaluationReason;
        Long version = (companyEntry != null && companyEntry.presentInDb())
                ? companyEntry.version()
                : platformEntry.version();
        String updatedBy = (companyEntry != null && companyEntry.presentInDb())
                ? companyEntry.updatedByDisplay()
                : platformEntry.updatedByDisplay();
        LocalDateTime updatedAt = (companyEntry != null && companyEntry.presentInDb())
                ? companyEntry.updatedAt()
                : platformEntry.updatedAt();

        if (!subsystemActive && key != ReferralConfigKey.REFERRAL_SUBSYSTEM_ENABLED) {
            effectiveEnabled = false;
            effectiveScope = "MANDATORY_PLATFORM_RESTRICTION";
            evaluationReason = "Blocked because master platform setting 'referral.subsystem.enabled' is false";
        } else if (!globalEnabled) {
            // Global disable cannot be bypassed by a company override
            effectiveEnabled = false;
            effectiveScope = platformEntry.presentInDb() ? "PLATFORM_GLOBAL_DISABLED" : "DEFAULT_DISABLED";
            evaluationReason = companyOverride != null && companyOverride
                    ? "Disabled globally at PLATFORM scope; company override cannot bypass global disable"
                    : "Disabled at global PLATFORM scope";
        } else if (companyOverride != null) {
            effectiveEnabled = companyOverride;
            effectiveScope = "COMPANY_OVERRIDE";
            evaluationReason = "Evaluated from authorized COMPANY override for company #" + companyId;
        } else if (platformEntry.presentInDb()) {
            effectiveEnabled = globalEnabled;
            effectiveScope = "PLATFORM_GLOBAL";
            evaluationReason = "Evaluated from persisted PLATFORM configuration";
        } else {
            effectiveEnabled = defaultEnabled;
            effectiveScope = "DEFAULT_CATALOGUE_VALUE";
            evaluationReason = "Evaluated from canonical catalogue default";
        }

        return ReferralFeatureFlagEvaluationDto.builder()
                .featureKey(key.getKey())
                .displayName(key.getDisplayName())
                .description(key.getDescription())
                .companyId(companyId)
                .enabled(effectiveEnabled)
                .globalEnabled(globalEnabled)
                .companyOverrideEnabled(companyOverride)
                .defaultEnabled(defaultEnabled)
                .editable(key.isEditable())
                .supportsCompanyOverride(key.supportsCompanyScope())
                .lockedByMandatoryRestriction(!subsystemActive || (!key.isEditable() && key.isMandatorySecurityRestriction()))
                .requiresConfirmation(key.isRequiresConfirmation())
                .effectiveScope(effectiveScope)
                .evaluationReason(evaluationReason)
                .version(version != null ? version : 1L)
                .updatedByDisplay(updatedBy)
                .updatedAt(updatedAt)
                .build();
    }

    private ReferralEffectiveConfigurationDto persistConfigurationChange(
            Authentication authentication,
            UserPrincipal principal,
            ReferralConfigKey key,
            ReferralConfigScope targetScope,
            Long companyId,
            String normalizedValue,
            Long expectedVersion,
            String changeReason) {

        Optional<ReferralConfigurationEntity> existingOpt = (targetScope == ReferralConfigScope.PLATFORM)
                ? configRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(key.getKey(), ReferralConfigScope.PLATFORM)
                : configRepository.findByConfigKeyAndConfigScopeAndCompanyId(key.getKey(), ReferralConfigScope.COMPANY, companyId);

        String previousValue;
        Long previousVersion;
        ReferralConfigurationEntity entity;

        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            previousValue = entity.getConfigValue();
            previousVersion = entity.getVersion() != null ? entity.getVersion() : 1L;

            if (expectedVersion != null && !expectedVersion.equals(previousVersion)) {
                throw new ReferralConflictException(
                        "REF-CFG-CONFLICT",
                        ReferralErrorCode.INVALID_STATUS_TRANSITION,
                        "Stale configuration version for '" + key.getKey() + "': expected version "
                                + expectedVersion + " but current persisted version is " + previousVersion + "."
                );
            }

            entity.setConfigValue(normalizedValue);
            entity.setVersion(previousVersion + 1L);
            entity.setChangeReason(changeReason != null && !changeReason.isBlank() ? changeReason.trim() : null);
            entity.setUpdatedByUserId(principal.getId());
            entity.setUpdatedByDisplay(resolveActorDisplayName(principal));
            entity.setEffectiveAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
        } else {
            if (expectedVersion != null && expectedVersion > 1L) {
                throw new ReferralConflictException(
                        "REF-CFG-CONFLICT",
                        ReferralErrorCode.INVALID_STATUS_TRANSITION,
                        "Stale configuration version for '" + key.getKey() + "': expected version "
                                + expectedVersion + " but no persisted override exists yet."
                );
            }
            previousValue = key.getDefaultValue();
            previousVersion = 0L;

            entity = ReferralConfigurationEntity.builder()
                    .configKey(key.getKey())
                    .configScope(targetScope)
                    .companyId(targetScope == ReferralConfigScope.COMPANY ? companyId : null)
                    .category(key.getCategory())
                    .valueType(key.getValueType())
                    .configValue(normalizedValue)
                    .version(1L)
                    .changeReason(changeReason != null && !changeReason.isBlank() ? changeReason.trim() : null)
                    .updatedByUserId(principal.getId())
                    .updatedByDisplay(resolveActorDisplayName(principal))
                    .effectiveAt(LocalDateTime.now())
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
        }

        ReferralConfigurationEntity saved = configRepository.save(entity);
        evictCache(key.getKey(), companyId);

        Map<String, Object> prevState = new LinkedHashMap<>();
        prevState.put("id", saved.getId());
        prevState.put("companyId", companyId);
        prevState.put("scope", targetScope.name());
        prevState.put("name", key.getKey());
        prevState.put("status", previousValue);

        Map<String, Object> nextState = new LinkedHashMap<>();
        nextState.put("id", saved.getId());
        nextState.put("companyId", companyId);
        nextState.put("scope", targetScope.name());
        nextState.put("name", key.getKey());
        nextState.put("status", saved.getConfigValue());

        String summary = String.format(
                "Updated %s referral %s '%s' from '%s' to '%s' (v%d)",
                targetScope.name(),
                key.isFeatureFlag() ? "feature flag" : "configuration",
                key.getKey(),
                previousValue,
                saved.getConfigValue(),
                saved.getVersion()
        );

        recordAuditEventIfAvailable(
                authentication,
                ReferralAuditEventType.REFERRAL_POLICY_UPDATED,
                key,
                companyId,
                ReferralAuditOutcome.SUCCESS,
                summary,
                prevState,
                nextState,
                changeReason
        );

        return resolveEffectiveSettingInternal(key, companyId);
    }

    private void validateDurationCrossConstraintSingle(ReferralConfigKey key, String normalizedValue, Long companyId) {
        if (key == ReferralConfigKey.MIN_CAMPAIGN_DURATION_DAYS) {
            int newMin = Integer.parseInt(normalizedValue);
            int currentMax = Integer.parseInt(
                    resolveEffectiveSettingInternal(ReferralConfigKey.MAX_CAMPAIGN_DURATION_DAYS, companyId).getEffectiveValue());
            validator.validateCrossSettingConstraints(newMin, currentMax);
        } else if (key == ReferralConfigKey.MAX_CAMPAIGN_DURATION_DAYS) {
            int newMax = Integer.parseInt(normalizedValue);
            int currentMin = Integer.parseInt(
                    resolveEffectiveSettingInternal(ReferralConfigKey.MIN_CAMPAIGN_DURATION_DAYS, companyId).getEffectiveValue());
            validator.validateCrossSettingConstraints(currentMin, newMax);
        }
    }

    private CachedConfigEntry getCachedOrFetch(ReferralConfigKey key, ReferralConfigScope scope, Long companyId) {
        String cacheKey = buildCacheKey(key.getKey(), scope, companyId);
        CachedConfigEntry cached = configCache.get(cacheKey);
        if (cached != null && !cached.isExpired()) {
            return cached;
        }

        try {
            Optional<ReferralConfigurationEntity> opt = (scope == ReferralConfigScope.PLATFORM)
                    ? configRepository.findByConfigKeyAndConfigScopeAndCompanyIdIsNull(key.getKey(), ReferralConfigScope.PLATFORM)
                    : configRepository.findByConfigKeyAndConfigScopeAndCompanyId(key.getKey(), ReferralConfigScope.COMPANY, companyId);

            CachedConfigEntry fresh;
            if (opt.isPresent()) {
                ReferralConfigurationEntity e = opt.get();
                // Validate stored value; if corrupted in DB, fall back safely
                String safeVal;
                try {
                    safeVal = validator.validateAndNormalizeValue(key, e.getConfigValue());
                } catch (Exception validationEx) {
                    log.error("Corrupted persisted value for key={} scope={} companyId={}; using safe fallback",
                            key.getKey(), scope, companyId);
                    safeVal = resolveSafeFallbackValue(key);
                }
                fresh = new CachedConfigEntry(
                        safeVal,
                        e.getVersion() != null ? e.getVersion() : 1L,
                        e.getChangeReason(),
                        e.getUpdatedByDisplay(),
                        e.getUpdatedAt(),
                        true,
                        System.currentTimeMillis() + CACHE_TTL_MILLIS
                );
            } else {
                fresh = new CachedConfigEntry(
                        key.getDefaultValue(),
                        1L,
                        null,
                        null,
                        null,
                        false,
                        System.currentTimeMillis() + CACHE_TTL_MILLIS
                );
            }

            if (configCache.size() >= MAX_CACHE_ENTRIES) {
                configCache.clear();
            }
            configCache.put(cacheKey, fresh);
            return fresh;
        } catch (Exception dbEx) {
            log.warn("Database lookup failed for referral config key={} scope={} companyId={}; applying fail-safe policy: {}",
                    key.getKey(), scope, companyId, dbEx.getMessage());
            return new CachedConfigEntry(
                    resolveSafeFallbackValue(key),
                    1L,
                    null,
                    "SAFE_FALLBACK",
                    null,
                    false,
                    System.currentTimeMillis() + 5_000L
            );
        }
    }

    private String resolveSafeFallbackValue(ReferralConfigKey key) {
        if (key.isMandatorySecurityRestriction() && key.getValueType() == ReferralConfigValueType.BOOLEAN) {
            return key == ReferralConfigKey.ENFORCE_ANTI_SELF_REFERRAL ? "true" : "false";
        }
        return key.getDefaultValue();
    }

    private void evictCache(String configKey, Long companyId) {
        configCache.remove(buildCacheKey(configKey, ReferralConfigScope.PLATFORM, null));
        if (companyId != null) {
            configCache.remove(buildCacheKey(configKey, ReferralConfigScope.COMPANY, companyId));
        } else {
            // Platform update affects all tenants that inherit this key
            String suffix = ":" + configKey;
            configCache.keySet().removeIf(k -> k.endsWith(suffix));
        }
    }

    private String buildCacheKey(String configKey, ReferralConfigScope scope, Long companyId) {
        return scope == ReferralConfigScope.PLATFORM
                ? "PLATFORM:" + configKey
                : "COMPANY:" + companyId + ":" + configKey;
    }

    private void enforceUpdateAuthorization(
            Authentication authentication,
            ReferralConfigKey key,
            ReferralConfigScope targetScope,
            Long companyId) {
        try {
            if (targetScope == ReferralConfigScope.PLATFORM) {
                authorizationService.requirePermission(authentication, ReferralPermission.REFERRAL_ADMINISTRATION_MANAGE);
            } else {
                authorizationService.requireCompanyPermission(authentication, ReferralPermission.REFERRAL_POLICY_MANAGE, companyId);
            }
        } catch (ReferralAccessDeniedException ex) {
            recordAuditEventIfAvailable(
                    authentication,
                    ReferralAuditEventType.AUDIT_ACCESS_DENIED,
                    key,
                    companyId,
                    ReferralAuditOutcome.DENIED,
                    "Denied unauthorized attempt to update " + targetScope + " configuration '" + key.getKey() + "'",
                    null,
                    null,
                    ex.getMessage()
            );
            throw ex;
        }
    }

    private Long resolveAuthorizedReadCompanyId(Authentication authentication, Long requestedCompanyId) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId != null ? requestedCompanyId : TenantContextHolder.getTenantId();
        if (effectiveCompanyId != null && !isPlatformAdmin) {
            verifyCompanyConfigReadAccess(authentication, effectiveCompanyId);
        }
        return effectiveCompanyId;
    }

    private void verifyCompanyConfigReadAccess(Authentication authentication, Long companyId) {
        boolean allowed = authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_POLICY_READ, companyId)
                || authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, companyId)
                || authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, companyId);

        if (!allowed) {
            recordAuditEventIfAvailable(
                    authentication,
                    ReferralAuditEventType.AUDIT_ACCESS_DENIED,
                    null,
                    companyId,
                    ReferralAuditOutcome.DENIED,
                    "Denied cross-tenant or unauthorized configuration read for companyId=" + companyId,
                    null,
                    null,
                    "User lacks active membership or configuration read permission in target company"
            );
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "Access denied: You are not authorized to view referral configuration for company ID " + companyId + "."
            );
        }
    }

    private void recordAuditEventIfAvailable(
            Authentication authentication,
            ReferralAuditEventType eventType,
            ReferralConfigKey key,
            Long companyId,
            ReferralAuditOutcome outcome,
            String summary,
            Map<String, Object> prevState,
            Map<String, Object> nextState,
            String reason) {
        if (auditService == null) {
            return;
        }
        try {
            if (outcome == ReferralAuditOutcome.SUCCESS) {
                auditService.recordEvent(
                        authentication,
                        eventType,
                        key != null && key.isFeatureFlag() ? "REFERRAL_FEATURE_FLAG" : "REFERRAL_CONFIGURATION",
                        null,
                        null,
                        null,
                        companyId,
                        outcome,
                        summary,
                        prevState,
                        nextState,
                        reason,
                        null,
                        "CONFIG_MANAGER",
                        key != null ? Map.of("configKey", key.getKey()) : null
                );
            } else {
                auditService.recordSecurityOrRejectionEvent(
                        authentication,
                        eventType,
                        null,
                        companyId,
                        outcome,
                        summary,
                        reason
                );
            }
        } catch (Exception ex) {
            log.warn("Audit logging callback warning during configuration operation: {}", ex.getMessage());
        }
    }

    private void recordOperationRejected(Authentication authentication, Long companyId, String summary) {
        if (auditService != null && authentication != null) {
            auditService.recordSecurityOrRejectionEvent(
                    authentication,
                    ReferralAuditEventType.REFERRAL_OPERATION_REJECTED,
                    null,
                    companyId,
                    ReferralAuditOutcome.REJECTED,
                    summary,
                    "Blocked by effective referral configuration or feature flag"
            );
        }
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)
                || !principal.isEnabled()) {
            throw new UnauthorizedException("Authentication is required to access referral configuration services.");
        }
        return principal;
    }

    private String resolveActorDisplayName(UserPrincipal principal) {
        String full = ((principal.getFirstName() != null ? principal.getFirstName() : "")
                + " " + (principal.getLastName() != null ? principal.getLastName() : "")).trim();
        return full.isBlank() ? "User #" + principal.getId() : full;
    }

    private ReferralConfigurationDefinitionDto toDefinitionDto(ReferralConfigKey key) {
        return ReferralConfigurationDefinitionDto.builder()
                .configKey(key.getKey())
                .enumName(key.name())
                .displayName(key.getDisplayName())
                .description(key.getDescription())
                .category(key.getCategory().name())
                .categoryDisplayName(key.getCategory().getDisplayName())
                .valueType(key.getValueType().name())
                .defaultValue(key.getDefaultValue())
                .supportedScope(key.getSupportedScope().name())
                .editable(key.isEditable())
                .featureFlag(key.isFeatureFlag())
                .mandatorySecurityRestriction(key.isMandatorySecurityRestriction())
                .requiresConfirmation(key.isRequiresConfirmation())
                .minValue(key.getMinValue())
                .maxValue(key.getMaxValue())
                .allowedValues(key.getAllowedValues())
                .securityImplications(key.getSecurityImplications())
                .missingValueBehavior(key.getMissingValueBehavior())
                .applicationConsumers(key.getApplicationConsumers())
                .build();
    }
}

