package com.hyrrapp.modules.billing.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanVersionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionImmutableException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionNotFoundException;
import com.hyrrapp.modules.billing.domain.model.Money;
import com.hyrrapp.modules.billing.domain.model.PlanLimits;
import com.hyrrapp.modules.billing.domain.model.PlanVersionAggregate;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlanCatalogServiceImpl implements PlanCatalogService {

    private final SubscriptionPlanRepository planRepository;
    private final PlanVersionRepository versionRepository;
    private final BillingAuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService;

    public void setSubscriptionCacheService(com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService) {
        this.subscriptionCacheService = subscriptionCacheService;
    }

    @Override
    @Transactional
    public PlanDefinitionDto createPlan(CreatePlanDraftRequest request, String actorEmail) {
        String name = (request.getName() != null && !request.getName().isBlank()) ? request.getName().trim() : "New Subscription Plan";
        String code = request.getCode();
        if (code == null || code.isBlank()) {
            code = name.toLowerCase().replaceAll("[^a-z0-9]+", "-");
        } else {
            code = code.trim().toUpperCase();
        }

        if (planRepository.findByCode(code).isPresent()) {
            throw new InvalidPlanConfigurationException("Subscription plan with code '" + code + "' already exists");
        }

        PlanAudience audience = request.getAudience() != null ? request.getAudience() : PlanAudience.COMPANY;
        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : BillingInterval.MONTHLY;
        BigDecimal price = request.getPrice() != null ? request.getPrice() : BigDecimal.ZERO;
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidPlanConfigurationException("Plan price cannot be negative: " + price);
        }
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency().trim().toUpperCase() : "INR";
        int trialDays = request.getTrialPeriodDays() != null ? request.getTrialPeriodDays() : 0;
        if (trialDays < 0) {
            throw new InvalidPlanConfigurationException("Trial period days cannot be negative: " + trialDays);
        }

        String featuresJson = toJsonString(request.getFeatures() != null ? request.getFeatures() : Collections.emptyList());
        String limitsJson = toJsonString(request.getFeatureLimits() != null ? request.getFeatureLimits() : Collections.emptyMap());

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .name(name)
                .code(code)
                .description(request.getDescription() != null ? request.getDescription().trim() : "")
                .audience(audience)
                .billingInterval(interval)
                .price(price)
                .currency(currency)
                .trialPeriodDays(trialDays)
                .featuresJson(featuresJson)
                .featureLimitsJson(limitsJson)
                .status(PlanStatus.ACTIVE)
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 1)
                .currentVersionNumber(1)
                .createdBy(actorEmail)
                .updatedBy(actorEmail)
                .build();

        SubscriptionPlanEntity savedPlan = planRepository.save(plan);

        // Create version 1
        PlanVersionEntity version1 = PlanVersionEntity.builder()
                .planId(savedPlan.getId())
                .planCode(savedPlan.getCode())
                .versionNumber(1)
                .name(savedPlan.getName())
                .description(savedPlan.getDescription())
                .audience(savedPlan.getAudience())
                .billingInterval(savedPlan.getBillingInterval())
                .price(savedPlan.getPrice())
                .currency(savedPlan.getCurrency())
                .trialPeriodDays(savedPlan.getTrialPeriodDays())
                .featuresJson(savedPlan.getFeaturesJson())
                .featureLimitsJson(savedPlan.getFeatureLimitsJson())
                .status(request.isPublishImmediately() ? PlanVersionStatus.PUBLISHED : PlanVersionStatus.DRAFT)
                .changeSummary(request.getChangeSummary() != null ? request.getChangeSummary() : "Initial plan creation")
                .effectiveStartDate(request.isPublishImmediately() ? LocalDateTime.now() : null)
                .publishedAt(request.isPublishImmediately() ? LocalDateTime.now() : null)
                .publishedBy(request.isPublishImmediately() ? actorEmail : null)
                .createdBy(actorEmail)
                .updatedBy(actorEmail)
                .build();

        PlanVersionEntity savedVersion = versionRepository.save(version1);

        if (request.isPublishImmediately()) {
            savedPlan.setActiveVersionId(savedVersion.getId());
            savedPlan.setCurrentVersionNumber(1);
            planRepository.save(savedPlan);
        }

        logAudit(actorEmail, "CREATE_PLAN", "SubscriptionPlan", savedPlan.getId().toString(),
                "Created plan: " + savedPlan.getName() + " (" + savedPlan.getCode() + ") with Version 1 (" + savedVersion.getStatus() + ")");

        return mapToPlanDefinitionDto(savedPlan, Collections.singletonList(savedVersion));
    }

    @Override
    @Transactional(readOnly = true)
    public PlanDefinitionDto getPlan(Long planId) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new InvalidPlanConfigurationException("Subscription plan not found: " + planId));
        List<PlanVersionEntity> versions = ensurePlanHasVersions(plan);
        return mapToPlanDefinitionDto(plan, versions);
    }

    @Override
    @Transactional(readOnly = true)
    public PlanDefinitionDto getPlanByCode(String code) {
        SubscriptionPlanEntity plan = planRepository.findByCode(code)
                .orElseThrow(() -> new InvalidPlanConfigurationException("Subscription plan not found with code: " + code));
        List<PlanVersionEntity> versions = ensurePlanHasVersions(plan);
        return mapToPlanDefinitionDto(plan, versions);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanDefinitionDto> getAllPlans(boolean includeAllVersions) {
        List<SubscriptionPlanEntity> plans = planRepository.findAll();
        List<PlanDefinitionDto> result = new ArrayList<>();
        for (SubscriptionPlanEntity plan : plans) {
            List<PlanVersionEntity> versions = includeAllVersions ? ensurePlanHasVersions(plan) : Collections.emptyList();
            result.add(mapToPlanDefinitionDto(plan, versions));
        }
        return result;
    }

    @Override
    @Transactional
    public PlanVersionDto createDraftVersion(Long planId, CreatePlanVersionRequest request, String actorEmail) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new InvalidPlanConfigurationException("Subscription plan not found: " + planId));

        int nextVersionNumber = getNextVersionNumber(planId);

        String name = (request.getName() != null && !request.getName().isBlank()) ? request.getName().trim() : plan.getName();
        BillingInterval interval = request.getBillingInterval() != null ? request.getBillingInterval() : plan.getBillingInterval();
        BigDecimal price = request.getPrice() != null ? request.getPrice() : plan.getPrice();
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidPlanConfigurationException("Plan price cannot be negative: " + price);
        }
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank()) ? request.getCurrency().trim().toUpperCase() : plan.getCurrency();
        int trialDays = request.getTrialPeriodDays() != null ? request.getTrialPeriodDays() : plan.getTrialPeriodDays();
        if (trialDays < 0) {
            throw new InvalidPlanConfigurationException("Trial period days cannot be negative: " + trialDays);
        }

        String featuresJson = request.getFeatures() != null ? toJsonString(request.getFeatures()) : plan.getFeaturesJson();
        String limitsJson = request.getFeatureLimits() != null ? toJsonString(request.getFeatureLimits()) : plan.getFeatureLimitsJson();

        PlanVersionEntity version = PlanVersionEntity.builder()
                .planId(plan.getId())
                .planCode(plan.getCode())
                .versionNumber(nextVersionNumber)
                .name(name)
                .description(request.getDescription() != null ? request.getDescription().trim() : plan.getDescription())
                .audience(plan.getAudience())
                .billingInterval(interval)
                .price(price)
                .currency(currency)
                .trialPeriodDays(trialDays)
                .featuresJson(featuresJson)
                .featureLimitsJson(limitsJson)
                .status(request.isPublishImmediately() ? PlanVersionStatus.PUBLISHED : PlanVersionStatus.DRAFT)
                .changeSummary(request.getChangeSummary() != null ? request.getChangeSummary() : "Draft version " + nextVersionNumber)
                .effectiveStartDate(request.isPublishImmediately() ? LocalDateTime.now() : null)
                .publishedAt(request.isPublishImmediately() ? LocalDateTime.now() : null)
                .publishedBy(request.isPublishImmediately() ? actorEmail : null)
                .createdBy(actorEmail)
                .updatedBy(actorEmail)
                .build();

        PlanVersionEntity saved = versionRepository.save(version);

        if (request.isPublishImmediately()) {
            retireExistingPublishedVersions(planId, saved.getId(), actorEmail);
            plan.setActiveVersionId(saved.getId());
            plan.setCurrentVersionNumber(nextVersionNumber);
            updatePlanCommercialMirror(plan, saved);
            planRepository.save(plan);
            if (subscriptionCacheService != null) {
                subscriptionCacheService.invalidateCatalog("Created and published version " + saved.getVersionNumber() + " for plan " + plan.getCode(), actorEmail);
            }
        }

        logAudit(actorEmail, "CREATE_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Created version " + saved.getVersionNumber() + " for plan " + plan.getCode() + " with status " + saved.getStatus());

        return mapToVersionDto(saved);
    }

    @Override
    @Transactional
    public PlanVersionDto cloneVersionAsDraft(Long sourceVersionId, String changeSummary, String actorEmail) {
        PlanVersionEntity source = versionRepository.findById(sourceVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(sourceVersionId));

        int nextVersionNumber = getNextVersionNumber(source.getPlanId());

        PlanVersionEntity clone = PlanVersionEntity.builder()
                .planId(source.getPlanId())
                .planCode(source.getPlanCode())
                .versionNumber(nextVersionNumber)
                .name(source.getName())
                .description(source.getDescription())
                .audience(source.getAudience())
                .billingInterval(source.getBillingInterval())
                .price(source.getPrice())
                .currency(source.getCurrency())
                .trialPeriodDays(source.getTrialPeriodDays())
                .featuresJson(source.getFeaturesJson())
                .featureLimitsJson(source.getFeatureLimitsJson())
                .status(PlanVersionStatus.DRAFT)
                .changeSummary(changeSummary != null ? changeSummary : "Cloned from version " + source.getVersionNumber())
                .createdBy(actorEmail)
                .updatedBy(actorEmail)
                .build();

        PlanVersionEntity saved = versionRepository.save(clone);

        logAudit(actorEmail, "CLONE_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Cloned version " + source.getVersionNumber() + " into new draft version " + saved.getVersionNumber() + " for plan " + source.getPlanCode());

        return mapToVersionDto(saved);
    }

    @Override
    @Transactional
    public PlanVersionDto updateDraftVersion(Long versionId, UpdatePlanVersionRequest request, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getStatus().isEditable()) {
            throw new PlanVersionImmutableException(versionId, "commercial_and_presentation_terms");
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            version.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            version.setDescription(request.getDescription().trim());
        }
        if (request.getBillingInterval() != null) {
            version.setBillingInterval(request.getBillingInterval());
        }
        if (request.getPrice() != null) {
            if (request.getPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new InvalidPlanConfigurationException("Price cannot be negative");
            }
            version.setPrice(request.getPrice());
        }
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            version.setCurrency(request.getCurrency().trim().toUpperCase());
        }
        if (request.getTrialPeriodDays() != null) {
            if (request.getTrialPeriodDays() < 0) {
                throw new InvalidPlanConfigurationException("Trial period days cannot be negative");
            }
            version.setTrialPeriodDays(request.getTrialPeriodDays());
        }
        if (request.getFeatures() != null) {
            version.setFeaturesJson(toJsonString(request.getFeatures()));
        }
        if (request.getFeatureLimits() != null) {
            version.setFeatureLimitsJson(toJsonString(request.getFeatureLimits()));
        }
        if (request.getChangeSummary() != null) {
            version.setChangeSummary(request.getChangeSummary().trim());
        }
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);
        logAudit(actorEmail, "UPDATE_PLAN_DRAFT", "PlanVersion", saved.getId().toString(),
                "Updated draft version " + saved.getVersionNumber() + " for plan " + saved.getPlanCode());

        return mapToVersionDto(saved);
    }

    @Override
    @Transactional
    public PlanVersionDto publishVersion(Long versionId, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() == PlanVersionStatus.PUBLISHED) {
            return mapToVersionDto(version); // Idempotent
        }

        if (version.getStatus() != PlanVersionStatus.DRAFT 
                && version.getStatus() != PlanVersionStatus.VALIDATED 
                && version.getStatus() != PlanVersionStatus.PENDING_APPROVAL 
                && version.getStatus() != PlanVersionStatus.SCHEDULED) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.PUBLISHED);
        }

        // Validate domain invariants before publishing
        PlanVersionAggregate aggregate = toAggregate(version);
        aggregate.publish(actorEmail, LocalDateTime.now());

        // Retire any currently published version of this plan
        retireExistingPublishedVersions(version.getPlanId(), version.getId(), actorEmail);

        // Apply published state
        version.setStatus(PlanVersionStatus.PUBLISHED);
        version.setPublishedAt(LocalDateTime.now());
        version.setPublishedBy(actorEmail);
        version.setEffectiveStartDate(LocalDateTime.now());
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity savedVersion = versionRepository.save(version);

        // Update parent plan active version reference and active terms
        SubscriptionPlanEntity plan = planRepository.findById(version.getPlanId())
                .orElseThrow(() -> new InvalidPlanConfigurationException("Parent plan not found: " + version.getPlanId()));
        plan.setActiveVersionId(savedVersion.getId());
        plan.setCurrentVersionNumber(savedVersion.getVersionNumber());
        updatePlanCommercialMirror(plan, savedVersion);
        planRepository.save(plan);

        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Published version " + savedVersion.getVersionNumber() + " for plan " + plan.getCode(), actorEmail);
        }

        logAudit(actorEmail, "PUBLISH_PLAN_VERSION", "PlanVersion", savedVersion.getId().toString(),
                "Published version " + savedVersion.getVersionNumber() + " for plan " + plan.getCode() + ". Terms are now immutable.");

        return mapToVersionDto(savedVersion);
    }

    @Override
    @Transactional
    public PlanVersionDto retireVersion(Long versionId, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.PUBLISHED) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.RETIRED);
        }

        version.setStatus(PlanVersionStatus.RETIRED);
        version.setEffectiveEndDate(LocalDateTime.now());
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Retired plan version " + saved.getVersionNumber() + " for plan " + saved.getPlanCode(), actorEmail);
        }

        logAudit(actorEmail, "RETIRE_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Retired plan version " + saved.getVersionNumber() + " for plan " + saved.getPlanCode());

        return mapToVersionDto(saved);
    }

    @Override
    @Transactional
    public PlanVersionDto archiveVersion(Long versionId, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() == PlanVersionStatus.PUBLISHED) {
            throw new InvalidPlanVersionTransitionException("Cannot archive an active PUBLISHED version directly. Retire it first.");
        }
        if (version.getStatus() == PlanVersionStatus.ARCHIVED) {
            return mapToVersionDto(version);
        }

        version.setStatus(PlanVersionStatus.ARCHIVED);
        version.setUpdatedBy(actorEmail);
        PlanVersionEntity saved = versionRepository.save(version);

        logAudit(actorEmail, "ARCHIVE_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Archived plan version " + saved.getVersionNumber() + " for plan " + saved.getPlanCode());

        return mapToVersionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanVersionDto> getPlanVersions(Long planId) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new InvalidPlanConfigurationException("Plan not found: " + planId));
        List<PlanVersionEntity> versions = ensurePlanHasVersions(plan);
        return versions.stream().map(this::mapToVersionDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanVersionDto getPlanVersion(Long versionId) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));
        return mapToVersionDto(version);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanDefinitionDto> getPublicCatalog(String audience) {
        long readGeneration = (subscriptionCacheService != null)
                ? subscriptionCacheService.getGeneration(com.hyrrapp.modules.billing.cache.CacheCategory.PLAN_CATALOG)
                : 1L;

        if (subscriptionCacheService != null) {
            Optional<List<PlanDefinitionDto>> cached = subscriptionCacheService.getPublishedCatalog(audience);
            if (cached.isPresent()) {
                return cached.get();
            }
        }

        List<SubscriptionPlanEntity> plans = planRepository.findByStatus(PlanStatus.ACTIVE);

        if (audience != null && !audience.isBlank() && !"ALL".equalsIgnoreCase(audience)) {
            try {
                String cleanAudience = audience.trim().toUpperCase();
                if ("USER".equals(cleanAudience) || "CANDIDATE".equals(cleanAudience)) {
                    cleanAudience = "INDIVIDUAL_USER";
                }
                final PlanAudience targetAudience = PlanAudience.valueOf(cleanAudience);
                plans = plans.stream().filter(p -> p.getAudience() == targetAudience).toList();
            } catch (IllegalArgumentException e) {
                log.warn("Invalid audience requested: {}", audience);
            }
        }

        List<PlanDefinitionDto> result = new ArrayList<>();
        for (SubscriptionPlanEntity plan : plans) {
            PlanVersionEntity activeVersion = null;
            if (plan.getActiveVersionId() != null) {
                activeVersion = versionRepository.findById(plan.getActiveVersionId()).orElse(null);
            }
            if (activeVersion == null || activeVersion.getStatus() != PlanVersionStatus.PUBLISHED) {
                activeVersion = versionRepository.findFirstByPlanIdAndStatusOrderByVersionNumberDesc(plan.getId(), PlanVersionStatus.PUBLISHED)
                        .orElse(null);
            }

            // Exclude plans that do not have any published version
            if (activeVersion != null && activeVersion.getStatus() == PlanVersionStatus.PUBLISHED) {
                result.add(mapToPlanDefinitionDto(plan, Collections.singletonList(activeVersion)));
            }
        }

        if (subscriptionCacheService != null) {
            subscriptionCacheService.putPublishedCatalog(audience, result, readGeneration);
        }

        return result;
    }

    @Override
    @Transactional
    public PlanVersionEntity resolveEffectiveVersionForSubscription(Long planId) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new InvalidPlanConfigurationException("Plan not found: " + planId));

        if (plan.getActiveVersionId() != null) {
            Optional<PlanVersionEntity> versionOpt = versionRepository.findById(plan.getActiveVersionId());
            if (versionOpt.isPresent() && versionOpt.get().getStatus() == PlanVersionStatus.PUBLISHED) {
                return versionOpt.get();
            }
        }

        Optional<PlanVersionEntity> latestPublished = versionRepository
                .findFirstByPlanIdAndStatusOrderByVersionNumberDesc(planId, PlanVersionStatus.PUBLISHED);
        if (latestPublished.isPresent()) {
            return latestPublished.get();
        }

        // Auto-bootstrap version 1 for legacy plan if no versions exist
        List<PlanVersionEntity> versions = ensurePlanHasVersions(plan);
        return versions.stream()
                .filter(v -> v.getStatus() == PlanVersionStatus.PUBLISHED)
                .findFirst()
                .orElse(versions.isEmpty() ? null : versions.get(0));
    }

    // ==========================================
    // HELPER & CONVERSION METHODS
    // ==========================================

    private int getNextVersionNumber(Long planId) {
        return versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(planId)
                .map(v -> v.getVersionNumber() + 1)
                .orElse(1);
    }

    private void retireExistingPublishedVersions(Long planId, Long excludeVersionId, String actorEmail) {
        List<PlanVersionEntity> existing = versionRepository.findByPlanIdOrderByVersionNumberDesc(planId);
        for (PlanVersionEntity v : existing) {
            if (!v.getId().equals(excludeVersionId) && v.getStatus() == PlanVersionStatus.PUBLISHED) {
                v.setStatus(PlanVersionStatus.RETIRED);
                v.setEffectiveEndDate(LocalDateTime.now());
                v.setUpdatedBy(actorEmail);
                versionRepository.save(v);
                logAudit(actorEmail, "RETIRE_PLAN_VERSION", "PlanVersion", v.getId().toString(),
                        "Retired version " + v.getVersionNumber() + " due to publication of version " + excludeVersionId);
            }
        }
    }

    private void updatePlanCommercialMirror(SubscriptionPlanEntity plan, PlanVersionEntity version) {
        plan.setName(version.getName());
        plan.setDescription(version.getDescription());
        plan.setBillingInterval(version.getBillingInterval());
        plan.setPrice(version.getPrice());
        plan.setCurrency(version.getCurrency());
        plan.setTrialPeriodDays(version.getTrialPeriodDays());
        plan.setFeaturesJson(version.getFeaturesJson());
        plan.setFeatureLimitsJson(version.getFeatureLimitsJson());
        plan.setUpdatedBy(version.getUpdatedBy());
    }

    private List<PlanVersionEntity> ensurePlanHasVersions(SubscriptionPlanEntity plan) {
        List<PlanVersionEntity> existing = versionRepository.findByPlanIdOrderByVersionNumberDesc(plan.getId());
        if (!existing.isEmpty()) {
            return existing;
        }

        // Bootstrap initial published version for existing plan
        PlanVersionEntity version1 = PlanVersionEntity.builder()
                .planId(plan.getId())
                .planCode(plan.getCode())
                .versionNumber(1)
                .name(plan.getName())
                .description(plan.getDescription())
                .audience(plan.getAudience())
                .billingInterval(plan.getBillingInterval())
                .price(plan.getPrice())
                .currency(plan.getCurrency())
                .trialPeriodDays(plan.getTrialPeriodDays())
                .featuresJson(plan.getFeaturesJson())
                .featureLimitsJson(plan.getFeatureLimitsJson())
                .status(PlanVersionStatus.PUBLISHED)
                .changeSummary("Initial baseline version bootstrapped from catalog")
                .effectiveStartDate(plan.getCreatedAt() != null ? plan.getCreatedAt() : LocalDateTime.now())
                .publishedAt(plan.getCreatedAt() != null ? plan.getCreatedAt() : LocalDateTime.now())
                .publishedBy(plan.getCreatedBy() != null ? plan.getCreatedBy() : "system")
                .createdBy(plan.getCreatedBy() != null ? plan.getCreatedBy() : "system")
                .updatedBy(plan.getUpdatedBy() != null ? plan.getUpdatedBy() : "system")
                .build();

        PlanVersionEntity saved = versionRepository.save(version1);
        plan.setActiveVersionId(saved.getId());
        plan.setCurrentVersionNumber(1);
        planRepository.save(plan);

        return Collections.singletonList(saved);
    }

    private PlanDefinitionDto mapToPlanDefinitionDto(SubscriptionPlanEntity plan, List<PlanVersionEntity> versions) {
        PlanVersionDto activeDto = null;
        if (plan.getActiveVersionId() != null) {
            activeDto = versions.stream()
                    .filter(v -> v.getId().equals(plan.getActiveVersionId()))
                    .findFirst()
                    .map(this::mapToVersionDto)
                    .orElse(null);
        }
        if (activeDto == null && !versions.isEmpty()) {
            activeDto = versions.stream()
                    .filter(v -> v.getStatus() == PlanVersionStatus.PUBLISHED)
                    .findFirst()
                    .map(this::mapToVersionDto)
                    .orElse(null);
        }

        return PlanDefinitionDto.builder()
                .id(plan.getId())
                .name(plan.getName())
                .code(plan.getCode())
                .description(plan.getDescription())
                .audience(plan.getAudience())
                .status(plan.getStatus())
                .displayOrder(plan.getDisplayOrder())
                .currentVersionNumber(plan.getCurrentVersionNumber())
                .activeVersionId(plan.getActiveVersionId())
                .currentPrice(plan.getPrice())
                .currency(plan.getCurrency())
                .billingInterval(plan.getBillingInterval())
                .activeVersion(activeDto)
                .versions(versions.stream().map(this::mapToVersionDto).toList())
                .createdAt(plan.getCreatedAt())
                .updatedAt(plan.getUpdatedAt())
                .build();
    }

    private PlanVersionDto mapToVersionDto(PlanVersionEntity entity) {
        Object parsedFeatures = null;
        if (entity.getFeaturesJson() != null && !entity.getFeaturesJson().isBlank()) {
            try {
                parsedFeatures = objectMapper.readValue(entity.getFeaturesJson(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                parsedFeatures = entity.getFeaturesJson();
            }
        }

        Object parsedLimits = null;
        if (entity.getFeatureLimitsJson() != null && !entity.getFeatureLimitsJson().isBlank()) {
            try {
                parsedLimits = objectMapper.readValue(entity.getFeatureLimitsJson(), new TypeReference<Map<String, Object>>() {});
            } catch (Exception e) {
                parsedLimits = entity.getFeatureLimitsJson();
            }
        }

        return PlanVersionDto.builder()
                .id(entity.getId())
                .planId(entity.getPlanId())
                .planCode(entity.getPlanCode())
                .versionNumber(entity.getVersionNumber())
                .name(entity.getName())
                .description(entity.getDescription())
                .audience(entity.getAudience())
                .billingInterval(entity.getBillingInterval())
                .price(entity.getPrice())
                .currency(entity.getCurrency())
                .trialPeriodDays(entity.getTrialPeriodDays())
                .features(parsedFeatures)
                .limits(parsedLimits)
                .status(entity.getStatus())
                .effectiveStartDate(entity.getEffectiveStartDate())
                .effectiveEndDate(entity.getEffectiveEndDate())
                .changeSummary(entity.getChangeSummary())
                .publishedAt(entity.getPublishedAt())
                .publishedBy(entity.getPublishedBy())
                .approvedBy(entity.getApprovedBy())
                .approvedAt(entity.getApprovedAt())
                .approvalNotes(entity.getApprovalNotes())
                .scheduledPublishAt(entity.getScheduledPublishAt())
                .scheduledJobId(entity.getScheduledJobId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .immutable(!entity.getStatus().isEditable())
                .build();
    }

    private PlanVersionAggregate toAggregate(PlanVersionEntity entity) {
        return PlanVersionAggregate.builder()
                .id(entity.getId())
                .planId(entity.getPlanId())
                .planCode(entity.getPlanCode())
                .versionNumber(entity.getVersionNumber())
                .name(entity.getName())
                .description(entity.getDescription())
                .audience(entity.getAudience())
                .billingInterval(entity.getBillingInterval())
                .price(Money.of(entity.getPrice(), entity.getCurrency()))
                .trialPeriodDays(entity.getTrialPeriodDays())
                .limits(PlanLimits.defaults())
                .status(entity.getStatus())
                .effectiveStartDate(entity.getEffectiveStartDate())
                .effectiveEndDate(entity.getEffectiveEndDate())
                .changeSummary(entity.getChangeSummary())
                .publishedAt(entity.getPublishedAt())
                .publishedBy(entity.getPublishedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .build();
    }

    private void logAudit(String actorEmail, String action, String targetEntity, String targetId, String summary) {
        BillingAuditLogEntity audit = BillingAuditLogEntity.builder()
                .actorEmail(actorEmail != null ? actorEmail : "superadmin@hyrrapp.com")
                .actorRole("SUPER_ADMIN")
                .action(action)
                .targetEntity(targetEntity)
                .targetEntityId(targetId)
                .safeSummary(summary)
                .build();
        auditLogRepository.save(audit);
    }

    private String toJsonString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }
}
