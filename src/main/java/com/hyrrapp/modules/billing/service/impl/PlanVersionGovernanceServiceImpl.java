package com.hyrrapp.modules.billing.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.billing.audit.AuditActionOutcome;
import com.hyrrapp.modules.billing.audit.AuditActorType;
import com.hyrrapp.modules.billing.audit.AuditEventCategory;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.audit.dto.BillingAuditEventRequest;
import com.hyrrapp.modules.billing.cache.SubscriptionCacheService;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.catalog.FeatureAudience;
import com.hyrrapp.modules.billing.catalog.FeatureCategory;
import com.hyrrapp.modules.billing.catalog.FeatureStatus;
import com.hyrrapp.modules.billing.catalog.SubscriptionFeatureCatalogService;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanVersionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionNotFoundException;
import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.catalog.EntitlementType;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.planbuilder.dto.PlanFeatureConfigurationItemDto;
import com.hyrrapp.modules.billing.planbuilder.dto.SavePlanConfigurationRequest;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.ControlledPlanPublishingService;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import com.hyrrapp.modules.billing.service.PlanVersionGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlanVersionGovernanceServiceImpl implements PlanVersionGovernanceService {

    private final PlanVersionRepository versionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PlanCapabilityRepository capabilityRepository;
    private final SubscriptionFeatureCatalogService catalogService;
    private final ControlledPlanPublishingService publishingService;
    private final PlanCatalogService planCatalogService;
    private final SubscriptionCacheService subscriptionCacheService;
    private final BillingAuditTrailService auditTrailService;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private DomainEventPublisher domainEventPublisher;

    @Override
    @Transactional
    public PlanVersionDto createOrUpdateDraftVersion(Long planId, SavePlanConfigurationRequest request, String changeNotes, String actorEmail) {
        String actor = StringUtils.hasText(actorEmail) ? actorEmail : "superadmin@hyrrapp.com";

        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", planId));

        // Optimistic locking guard on plan version if provided
        if (request != null && request.getVersion() != null && !request.getVersion().equals(plan.getVersion())) {
            throw new BadRequestException("Plan configuration conflict: Plan has been modified by another administrator (version mismatch: expected "
                    + plan.getVersion() + ", got " + request.getVersion() + "). Please reload latest configuration.");
        }

        // Check if an editable draft already exists for this plan
        List<PlanVersionEntity> existingDrafts = versionRepository.findByPlanIdAndStatus(planId, PlanVersionStatus.DRAFT);
        existingDrafts.addAll(versionRepository.findByPlanIdAndStatus(planId, PlanVersionStatus.VALIDATED));

        PlanVersionEntity draftVersion;
        if (!existingDrafts.isEmpty()) {
            draftVersion = existingDrafts.get(0);
            draftVersion.setUpdatedBy(actor);
            if (StringUtils.hasText(changeNotes)) {
                draftVersion.setChangeSummary(changeNotes.trim());
            }
        } else {
            int nextVersion = versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(planId)
                    .map(v -> v.getVersionNumber() + 1)
                    .orElse(1);

            draftVersion = PlanVersionEntity.builder()
                    .planId(plan.getId())
                    .planCode(plan.getCode())
                    .versionNumber(nextVersion)
                    .name(plan.getName())
                    .description(plan.getDescription())
                    .audience(plan.getAudience())
                    .billingInterval(plan.getBillingInterval())
                    .price(plan.getPrice())
                    .currency(plan.getCurrency() != null ? plan.getCurrency() : "INR")
                    .trialPeriodDays(plan.getTrialPeriodDays() != null ? plan.getTrialPeriodDays() : 0)
                    .featuresJson(plan.getFeaturesJson())
                    .featureLimitsJson(plan.getFeatureLimitsJson())
                    .status(PlanVersionStatus.DRAFT)
                    .changeSummary(StringUtils.hasText(changeNotes) ? changeNotes.trim() : "Draft configuration update")
                    .createdBy(actor)
                    .updatedBy(actor)
                    .build();
            draftVersion = versionRepository.save(draftVersion);
        }

        // Process features payload if supplied
        if (request != null && request.getFeatures() != null && !request.getFeatures().isEmpty()) {
            // Validate against catalog constraints (e.g. mandatory features cannot be disabled)
            validateProposedFeatures(plan, request.getFeatures());

            final Long currentDraftVersionId = draftVersion.getId();
            final Long currentPlanId = plan.getId();
            Map<String, Object> featureLimitsMap = new LinkedHashMap<>();
            List<String> enabledFeaturesList = new ArrayList<>();

            for (PlanFeatureConfigurationItemDto proposed : request.getFeatures()) {
                String key = proposed.getFeatureKey();
                boolean enabled = Boolean.TRUE.equals(proposed.getEnabled());
                if (enabled) {
                    enabledFeaturesList.add(key);
                }

                // Persist version-scoped capability
                Optional<PlanCapabilityEntity> capOpt = capabilityRepository
                        .findByPlanVersionIdAndFeatureCode(currentDraftVersionId, key);

                PlanCapabilityEntity cap = capOpt.orElseGet(() -> {
                    PlanCapabilityEntity newCap = new PlanCapabilityEntity();
                    newCap.setPlanId(currentPlanId);
                    newCap.setPlanVersionId(currentDraftVersionId);
                    newCap.setFeatureCode(key);
                    newCap.setCreatedAt(LocalDateTime.now());
                    return newCap;
                });

                cap.setFeatureName(proposed.getDisplayName());
                EntitlementValueType valType = EntitlementValueType.BOOLEAN;
                if (proposed.getEntitlementType() == EntitlementType.NUMERIC_LIMIT) {
                    valType = Boolean.TRUE.equals(proposed.getIsUnlimited())
                            ? EntitlementValueType.UNLIMITED
                            : EntitlementValueType.NUMERIC;
                }
                cap.setValueType(valType);
                cap.setIsIncluded(enabled);
                cap.setBooleanValue(enabled);
                cap.setNumericLimit(enabled ? proposed.getNumericLimit() : null);
                cap.setIsUnlimited(enabled && Boolean.TRUE.equals(proposed.getIsUnlimited()));
                cap.setConfigJson(enabled ? proposed.getStructuredConfigJson() : null);
                cap.setStatus(PlanCapabilityStatus.ACTIVE);
                cap.setUpdatedAt(LocalDateTime.now());

                capabilityRepository.save(cap);

                // Populate JSON limit snapshot
                Map<String, Object> itemSnapshot = new LinkedHashMap<>();
                itemSnapshot.put("enabled", enabled);
                if (proposed.getEntitlementType() == EntitlementType.NUMERIC_LIMIT) {
                    itemSnapshot.put("limit", proposed.getNumericLimit());
                    itemSnapshot.put("isUnlimited", Boolean.TRUE.equals(proposed.getIsUnlimited()));
                } else if (proposed.getEntitlementType() == EntitlementType.STRUCTURED_CONFIG) {
                    itemSnapshot.put("config", proposed.getStructuredConfigJson());
                }
                featureLimitsMap.put(key, itemSnapshot);
            }

            try {
                draftVersion.setFeaturesJson(objectMapper.writeValueAsString(enabledFeaturesList));
                draftVersion.setFeatureLimitsJson(objectMapper.writeValueAsString(featureLimitsMap));
            } catch (Exception e) {
                log.warn("Failed to serialize feature JSON for draft version {}: {}", draftVersion.getId(), e.getMessage());
            }
        }

        // Validate draft configuration through the pre-publication engine
        draftVersion.setStatus(PlanVersionStatus.DRAFT);
        PlanVersionEntity savedDraft = versionRepository.save(draftVersion);

        PlanValidationResultDto validationResult = publishingService.validateDraftVersion(savedDraft.getId());
        if (validationResult.isValid()) {
            savedDraft.setStatus(PlanVersionStatus.VALIDATED);
            savedDraft = versionRepository.save(savedDraft);
        }

        recordAudit(actor, "SAVE_DRAFT_PLAN_VERSION", "PlanVersion", savedDraft.getId().toString(),
                "Saved draft version " + savedDraft.getVersionNumber() + " for plan [" + plan.getCode() + "] (Status: " + savedDraft.getStatus() + ").",
                savedDraft.getChangeSummary());

        return planCatalogService.getPlanVersion(savedDraft.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PlanVersionDto getVersionDetails(Long planId, Long versionId) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }

        return planCatalogService.getPlanVersion(versionId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanVersionDto> getPlanVersionHistory(Long planId) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", planId));

        return planCatalogService.getPlanVersions(plan.getId());
    }

    @Override
    @Transactional
    public PlanValidationResultDto validateVersion(Long planId, Long versionId) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }

        return publishingService.validateDraftVersion(versionId);
    }

    @Override
    @Transactional(readOnly = true)
    public PlanVersionDiffDto previewVersionDiffAndImpact(Long planId, Long draftVersionId) {
        PlanVersionEntity draft = versionRepository.findById(draftVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(draftVersionId));

        if (!draft.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + draftVersionId + " does not belong to plan " + planId);
        }

        return publishingService.previewVersionDiff(draftVersionId);
    }

    @Override
    @Transactional
    public PlanVersionDto submitForApproval(Long planId, Long versionId, String changeNotes, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }

        return publishingService.submitForApproval(versionId, changeNotes, actorEmail);
    }

    @Override
    @Transactional
    public PlanVersionDto approveVersion(Long planId, Long versionId, PlanApprovalRequest request, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }

        return publishingService.approveVersion(versionId, request, actorEmail);
    }

    @Override
    @Transactional
    public PlanVersionDto rejectVersion(Long planId, Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }

        return publishingService.rejectVersion(versionId, reason, actorEmail);
    }

    @Override
    @Transactional
    public PlanVersionDto activateApprovedVersion(Long planId, Long versionId, Long expectedPlanVersion, String actorEmail) {
        String actor = StringUtils.hasText(actorEmail) ? actorEmail : "superadmin@hyrrapp.com";

        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", planId));

        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }

        // Optimistic concurrency control check
        if (expectedPlanVersion != null && !expectedPlanVersion.equals(plan.getVersion())) {
            throw new BadRequestException("Plan configuration conflict: Plan has been modified by another administrator (version mismatch: expected "
                    + plan.getVersion() + ", got " + expectedPlanVersion + "). Please reload latest configuration.");
        }

        // Check validation status
        PlanValidationResultDto validation = publishingService.validateDraftVersion(versionId);
        if (!validation.isValid()) {
            throw new InvalidPlanConfigurationException("Cannot activate plan version with validation errors.");
        }

        // Check approval requirement policy
        BillingConfigurationDto config = publishingService.getBillingConfiguration();
        PlanVersionDiffDto diff = publishingService.previewVersionDiff(versionId);
        boolean requiresApproval = config.isApprovalRequiredForPublication() || diff.isApprovalRequired() || diff.isHasSensitiveDowngrades();

        if (requiresApproval && version.getApprovedAt() == null) {
            throw new InvalidPlanConfigurationException("Plan version contains sensitive changes or requires formal approval prior to activation.");
        }

        // 1. Mark existing published versions for this plan as SUPERSEDED
        List<PlanVersionEntity> existingVersions = versionRepository.findByPlanIdOrderByVersionNumberDesc(planId);
        for (PlanVersionEntity prev : existingVersions) {
            if (!prev.getId().equals(version.getId()) && prev.getStatus() == PlanVersionStatus.PUBLISHED) {
                prev.setStatus(PlanVersionStatus.SUPERSEDED);
                prev.setEffectiveEndDate(LocalDateTime.now());
                prev.setUpdatedBy(actor);
                versionRepository.save(prev);
                recordAudit(actor, "SUPERSEDE_PLAN_VERSION", "PlanVersion", prev.getId().toString(),
                        "Version " + prev.getVersionNumber() + " superseded by publication of Version " + version.getVersionNumber(), null);
            }
        }

        // 2. Set newly activated version to PUBLISHED
        LocalDateTime now = LocalDateTime.now();
        version.setStatus(PlanVersionStatus.PUBLISHED);
        version.setPublishedAt(now);
        version.setPublishedBy(actor);
        version.setEffectiveStartDate(now);
        version.setUpdatedBy(actor);
        PlanVersionEntity publishedVersion = versionRepository.save(version);

        // 3. Atomically update parent SubscriptionPlanEntity
        plan.setActiveVersionId(publishedVersion.getId());
        plan.setCurrentVersionNumber(publishedVersion.getVersionNumber());
        plan.setName(publishedVersion.getName());
        plan.setDescription(publishedVersion.getDescription());
        plan.setBillingInterval(publishedVersion.getBillingInterval());
        plan.setPrice(publishedVersion.getPrice());
        plan.setCurrency(publishedVersion.getCurrency());
        plan.setTrialPeriodDays(publishedVersion.getTrialPeriodDays());
        plan.setFeaturesJson(publishedVersion.getFeaturesJson());
        plan.setFeatureLimitsJson(publishedVersion.getFeatureLimitsJson());
        plan.setUpdatedBy(actor);
        plan.setUpdatedAt(now);
        SubscriptionPlanEntity savedPlan = planRepository.save(plan);

        // 4. Synchronize version capabilities to live baseline (planVersionId is null)
        syncVersionCapabilitiesToBaseline(publishedVersion, savedPlan);

        // 5. Invalidate caches across the platform
        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Activated version " + publishedVersion.getVersionNumber()
                    + " for plan " + savedPlan.getCode(), actor);
        }

        // 6. Publish outbox domain event
        publishPlanActivatedDomainEvent(savedPlan, publishedVersion, actor);

        // 7. Record tamper-evident cryptographic audit log
        recordAudit(actor, "PLAN_VERSION_ACTIVATED", "PlanVersion", publishedVersion.getId().toString(),
                "Atomically activated Version " + publishedVersion.getVersionNumber() + " for plan [" + savedPlan.getCode() + "]. Terms are now live and immutable.",
                publishedVersion.getChangeSummary());

        return planCatalogService.getPlanVersion(publishedVersion.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto restoreHistoricalVersion(Long planId, Long historicalVersionId, String reason, String actorEmail) {
        String actor = StringUtils.hasText(actorEmail) ? actorEmail : "superadmin@hyrrapp.com";

        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", planId));

        PlanVersionEntity historical = versionRepository.findById(historicalVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(historicalVersionId));

        if (!historical.getPlanId().equals(planId)) {
            throw new BadRequestException("Historical version " + historicalVersionId + " does not belong to plan " + planId);
        }

        // Safe Rollback Principle: NEVER delete or mutate historical records in place.
        // Compute next forward version number.
        int nextVersionNumber = versionRepository.findFirstByPlanIdOrderByVersionNumberDesc(planId)
                .map(v -> v.getVersionNumber() + 1)
                .orElse(1);

        String changeSummary = "Restored from Version " + historical.getVersionNumber()
                + (StringUtils.hasText(reason) ? ": " + reason.trim() : " (Historical configuration rollback)");

        PlanVersionEntity forwardDraft = PlanVersionEntity.builder()
                .planId(plan.getId())
                .planCode(plan.getCode())
                .versionNumber(nextVersionNumber)
                .name(historical.getName())
                .description(historical.getDescription())
                .audience(historical.getAudience())
                .billingInterval(historical.getBillingInterval())
                .price(historical.getPrice())
                .currency(historical.getCurrency())
                .trialPeriodDays(historical.getTrialPeriodDays())
                .featuresJson(historical.getFeaturesJson())
                .featureLimitsJson(historical.getFeatureLimitsJson())
                .status(PlanVersionStatus.DRAFT)
                .changeSummary(changeSummary)
                .createdBy(actor)
                .updatedBy(actor)
                .build();

        PlanVersionEntity savedDraft = versionRepository.save(forwardDraft);

        // Copy capabilities from historical version to new draft
        List<PlanCapabilityEntity> histCaps = capabilityRepository.findByPlanVersionId(historical.getId());
        if (!histCaps.isEmpty()) {
            for (PlanCapabilityEntity hc : histCaps) {
                PlanCapabilityEntity copy = new PlanCapabilityEntity();
                copy.setPlanId(plan.getId());
                copy.setPlanVersionId(savedDraft.getId());
                copy.setFeatureCode(hc.getFeatureCode());
                copy.setFeatureName(hc.getFeatureName());
                copy.setValueType(hc.getValueType());
                copy.setIsIncluded(hc.getIsIncluded());
                copy.setBooleanValue(hc.getBooleanValue());
                copy.setNumericLimit(hc.getNumericLimit());
                copy.setIsUnlimited(hc.getIsUnlimited());
                copy.setConfigJson(hc.getConfigJson());
                copy.setStatus(PlanCapabilityStatus.ACTIVE);
                copy.setCreatedAt(LocalDateTime.now());
                copy.setUpdatedAt(LocalDateTime.now());
                capabilityRepository.save(copy);
            }
        } else if (historical.getFeatureLimitsJson() != null) {
            // Synthesize from limits JSON if historical caps were not version-tagged
            synthesizeCapabilitiesFromLimitsJson(savedDraft.getId(), plan.getId(), historical.getFeatureLimitsJson());
        }

        // Validate draft
        PlanValidationResultDto validationResult = publishingService.validateDraftVersion(savedDraft.getId());
        if (validationResult.isValid()) {
            savedDraft.setStatus(PlanVersionStatus.VALIDATED);
            savedDraft = versionRepository.save(savedDraft);
        }

        recordAudit(actor, "RESTORE_HISTORICAL_PLAN_VERSION", "PlanVersion", savedDraft.getId().toString(),
                "Created forward draft Version " + nextVersionNumber + " by restoring configuration of historical Version "
                        + historical.getVersionNumber() + " for plan [" + plan.getCode() + "].",
                changeSummary);

        return planCatalogService.getPlanVersion(savedDraft.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto schedulePublication(Long planId, Long versionId, SchedulePublicationRequest request, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));
        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }
        return publishingService.schedulePublication(versionId, request, actorEmail);
    }

    @Override
    @Transactional
    public PlanVersionDto deprecateVersion(Long planId, Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));
        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }
        return publishingService.deprecateVersion(versionId, reason, actorEmail);
    }

    @Override
    @Transactional
    public PlanVersionDto retireVersion(Long planId, Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));
        if (!version.getPlanId().equals(planId)) {
            throw new BadRequestException("Version " + versionId + " does not belong to plan " + planId);
        }
        return publishingService.retireVersion(versionId, reason, actorEmail);
    }

    // ==========================================
    // PRIVATE HELPER ROUTINES
    // ==========================================

    private void syncVersionCapabilitiesToBaseline(PlanVersionEntity version, SubscriptionPlanEntity plan) {
        List<PlanCapabilityEntity> versionCaps = capabilityRepository.findByPlanVersionId(version.getId());

        if (!versionCaps.isEmpty()) {
            for (PlanCapabilityEntity vc : versionCaps) {
                PlanCapabilityEntity baseline = capabilityRepository
                        .findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(plan.getId(), vc.getFeatureCode())
                        .orElseGet(() -> {
                            PlanCapabilityEntity newCap = new PlanCapabilityEntity();
                            newCap.setPlanId(plan.getId());
                            newCap.setPlanVersionId(null);
                            newCap.setFeatureCode(vc.getFeatureCode());
                            newCap.setCreatedAt(LocalDateTime.now());
                            return newCap;
                        });

                baseline.setFeatureName(vc.getFeatureName());
                baseline.setValueType(vc.getValueType());
                baseline.setIsIncluded(vc.getIsIncluded());
                baseline.setBooleanValue(vc.getBooleanValue());
                baseline.setNumericLimit(vc.getNumericLimit());
                baseline.setIsUnlimited(vc.getIsUnlimited());
                baseline.setConfigJson(vc.getConfigJson());
                baseline.setStatus(PlanCapabilityStatus.ACTIVE);
                baseline.setUpdatedAt(LocalDateTime.now());
                capabilityRepository.save(baseline);
            }
        } else if (version.getFeatureLimitsJson() != null) {
            synthesizeCapabilitiesFromLimitsJson(null, plan.getId(), version.getFeatureLimitsJson());
        }
    }

    private void synthesizeCapabilitiesFromLimitsJson(Long versionId, Long planId, String limitsJson) {
        try {
            Map<String, Map<String, Object>> map = objectMapper.readValue(limitsJson, new TypeReference<>() {});
            for (Map.Entry<String, Map<String, Object>> entry : map.entrySet()) {
                String key = entry.getKey();
                Map<String, Object> details = entry.getValue();

                boolean enabled = Boolean.TRUE.equals(details.get("enabled"));
                Long limit = details.get("limit") != null ? Long.valueOf(details.get("limit").toString()) : null;
                boolean isUnlimited = Boolean.TRUE.equals(details.get("isUnlimited"));
                String config = details.get("config") != null ? details.get("config").toString() : null;

                PlanCapabilityEntity cap;
                if (versionId != null) {
                    cap = capabilityRepository.findByPlanVersionIdAndFeatureCode(versionId, key)
                            .orElseGet(() -> {
                                PlanCapabilityEntity c = new PlanCapabilityEntity();
                                c.setPlanId(planId);
                                c.setPlanVersionId(versionId);
                                c.setFeatureCode(key);
                                c.setCreatedAt(LocalDateTime.now());
                                return c;
                            });
                } else {
                    cap = capabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(planId, key)
                            .orElseGet(() -> {
                                PlanCapabilityEntity c = new PlanCapabilityEntity();
                                c.setPlanId(planId);
                                c.setPlanVersionId(null);
                                c.setFeatureCode(key);
                                c.setCreatedAt(LocalDateTime.now());
                                return c;
                            });
                }

                cap.setFeatureName(key);
                cap.setIsIncluded(enabled);
                cap.setBooleanValue(enabled);
                cap.setNumericLimit(limit);
                cap.setIsUnlimited(isUnlimited);
                cap.setConfigJson(config);
                cap.setValueType(isUnlimited ? EntitlementValueType.UNLIMITED : (limit != null ? EntitlementValueType.NUMERIC : EntitlementValueType.BOOLEAN));
                cap.setStatus(PlanCapabilityStatus.ACTIVE);
                cap.setUpdatedAt(LocalDateTime.now());
                capabilityRepository.save(cap);
            }
        } catch (Exception e) {
            log.warn("Could not synthesize capabilities from limits JSON: {}", e.getMessage());
        }
    }

    private void validateProposedFeatures(SubscriptionPlanEntity plan, List<PlanFeatureConfigurationItemDto> items) {
        FeatureAudience audience = (plan.getAudience() == PlanAudience.COMPANY)
                ? FeatureAudience.COMPANY
                : FeatureAudience.INDIVIDUAL_USER;

        List<FeatureCatalogDto> catalogFeatures = catalogService.listFeatures(null, audience, null, FeatureStatus.ACTIVE, null);
        Map<String, FeatureCatalogDto> catalogMap = catalogFeatures.stream()
                .collect(Collectors.toMap(FeatureCatalogDto::getFeatureKey, f -> f));

        List<String> errors = new ArrayList<>();

        for (PlanFeatureConfigurationItemDto item : items) {
            FeatureCatalogDto cat = catalogMap.get(item.getFeatureKey());
            if (cat != null) {
                if (Boolean.TRUE.equals(cat.getIsMandatory()) && !Boolean.TRUE.equals(item.getEnabled())) {
                    errors.add("Cannot disable mandatory platform capability: " + cat.getFeatureKey() + " (" + cat.getDisplayName() + ")");
                }
            }
        }

        if (!errors.isEmpty()) {
            throw new BadRequestException("Draft version validation failed: " + String.join("; ", errors));
        }
    }

    private void publishPlanActivatedDomainEvent(SubscriptionPlanEntity plan, PlanVersionEntity version, String actorEmail) {
        if (domainEventPublisher != null) {
            try {
                domainEventPublisher.publish(DomainEvent.builder()
                        .eventType(EventType.SUBSCRIPTION_PLAN_CHANGED)
                        .aggregateType("SubscriptionPlan")
                        .aggregateId(plan.getId())
                        .payload(Map.of(
                                "planId", plan.getId(),
                                "planCode", plan.getCode(),
                                "versionId", version.getId(),
                                "versionNumber", version.getVersionNumber(),
                                "action", "VERSION_ACTIVATED",
                                "actor", actorEmail
                        ))
                        .occurredAt(LocalDateTime.now())
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to publish version activated outbox event: {}", ex.getMessage());
            }
        }
    }

    private void recordAudit(String actorEmail, String action, String targetType, String targetId, String summary, String diffNotes) {
        try {
            auditTrailService.recordEvent(BillingAuditEventRequest.builder()
                    .actorEmail(actorEmail)
                    .actorType(AuditActorType.SUPER_ADMIN)
                    .actorRole("SUPER_ADMIN")
                    .action(action)
                    .eventCategory(AuditEventCategory.PLAN_PRICING)
                    .targetEntity(targetType)
                    .targetEntityId(targetId)
                    .safeSummary(summary)
                    .reason(diffNotes)
                    .outcome(AuditActionOutcome.SUCCESS)
                    .severity("INFO")
                    .build());
        } catch (Exception ex) {
            log.warn("Failed to record governance audit trail: {}", ex.getMessage());
        }
    }
}

