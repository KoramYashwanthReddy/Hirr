package com.hyrrapp.modules.billing.planbuilder;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.catalog.*;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import com.hyrrapp.modules.billing.catalog.dto.FeatureValidationResultDto;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import com.hyrrapp.modules.billing.planbuilder.dto.*;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DynamicPlanBuilderServiceImpl implements DynamicPlanBuilderService {

    private final SubscriptionPlanRepository planRepository;
    private final PlanCapabilityRepository capabilityRepository;
    private final SubscriptionFeatureCatalogService catalogService;
    private final FeatureDependencyValidationEngine dependencyEngine;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.hyrrapp.modules.billing.service.SuperAdminBillingService billingService;

    @Override
    @Transactional(readOnly = true)
    public List<PlanSummaryDto> getManageablePlans(PlanAudience audience) {
        List<SubscriptionPlanEntity> plans;
        if (audience != null) {
            plans = planRepository.findByAudience(audience);
        } else {
            plans = planRepository.findAll();
        }

        plans.sort(Comparator.comparing(SubscriptionPlanEntity::getAudience)
                .thenComparing(p -> p.getDisplayOrder() != null ? p.getDisplayOrder() : 999)
                .thenComparing(SubscriptionPlanEntity::getName));

        return plans.stream().map(this::mapToSummaryDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PlanConfigurationDto getPlanConfiguration(Long planId) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", planId));

        // Get applicable catalog features based on plan audience
        FeatureAudience featureAudience = (plan.getAudience() == PlanAudience.COMPANY)
                ? FeatureAudience.COMPANY
                : FeatureAudience.INDIVIDUAL_USER;

        List<FeatureCatalogDto> catalogFeatures = catalogService.listFeatures(
                null,
                featureAudience,
                null,
                FeatureStatus.ACTIVE,
                null
        );

        // Load existing saved capabilities for this plan
        List<PlanCapabilityEntity> existingCapabilities = capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(planId);
        Map<String, PlanCapabilityEntity> capMap = existingCapabilities.stream()
                .collect(Collectors.toMap(PlanCapabilityEntity::getFeatureCode, c -> c, (a, b) -> a));

        List<PlanFeatureConfigurationItemDto> items = new ArrayList<>();

        for (FeatureCatalogDto feat : catalogFeatures) {
            PlanCapabilityEntity cap = capMap.get(feat.getFeatureKey());
            boolean enabled;
            Long numericLimit = null;
            boolean isUnlimited = false;
            String structuredConfig = null;

            if (cap != null) {
                enabled = Boolean.TRUE.equals(cap.getIsIncluded()) &&
                        (cap.getBooleanValue() == null || Boolean.TRUE.equals(cap.getBooleanValue()));
                numericLimit = cap.getNumericLimit();
                isUnlimited = Boolean.TRUE.equals(cap.getIsUnlimited());
                structuredConfig = cap.getConfigJson();
            } else {
                // If not explicitly configured yet
                if (Boolean.TRUE.equals(feat.getIsMandatory())) {
                    enabled = true;
                } else {
                    enabled = parseDefaultEnabled(feat.getDefaultConfigJson());
                }
                numericLimit = parseDefaultNumericLimit(feat.getDefaultConfigJson());
                isUnlimited = parseDefaultIsUnlimited(feat.getDefaultConfigJson());
                structuredConfig = feat.getDefaultConfigJson();
            }

            // Mandatory features must always stay enabled
            if (Boolean.TRUE.equals(feat.getIsMandatory())) {
                enabled = true;
            }

            items.add(PlanFeatureConfigurationItemDto.builder()
                    .featureKey(feat.getFeatureKey())
                    .displayName(feat.getDisplayName())
                    .description(feat.getDescription())
                    .category(feat.getCategory())
                    .entitlementType(feat.getEntitlementType())
                    .audience(feat.getAudience())
                    .classification(feat.getClassification())
                    .isMandatory(Boolean.TRUE.equals(feat.getIsMandatory()))
                    .enabled(enabled)
                    .numericLimit(numericLimit)
                    .isUnlimited(isUnlimited)
                    .structuredConfigJson(structuredConfig)
                    .configSchemaJson(feat.getConfigSchemaJson())
                    .defaultConfigJson(feat.getDefaultConfigJson())
                    .dependencies(feat.getDependencies())
                    .incompatibilities(feat.getIncompatibilities())
                    .usageMetricKey(feat.getUsageMetricKey())
                    .usageMetricUnit(feat.getUsageMetricUnit())
                    .build());
        }

        // Sort items by category and display name
        items.sort(Comparator.comparing(PlanFeatureConfigurationItemDto::getCategory)
                .thenComparing(PlanFeatureConfigurationItemDto::getDisplayName));

        return PlanConfigurationDto.builder()
                .planId(plan.getId())
                .planCode(plan.getCode())
                .planName(plan.getName())
                .description(plan.getDescription())
                .audience(plan.getAudience())
                .billingInterval(plan.getBillingInterval())
                .price(plan.getPrice())
                .currency(plan.getCurrency())
                .status(plan.getStatus())
                .version(plan.getVersion())
                .activeVersionId(plan.getActiveVersionId())
                .currentVersionNumber(plan.getCurrentVersionNumber())
                .features(items)
                .updatedAt(plan.getUpdatedAt())
                .updatedBy(plan.getUpdatedBy())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanConfigurationReviewDto reviewConfigurationChanges(Long planId, SavePlanConfigurationRequest request) {
        if (request == null || request.getFeatures() == null) {
            throw new BadRequestException("Configuration request cannot be null");
        }

        PlanConfigurationDto current = getPlanConfiguration(planId);
        Map<String, PlanFeatureConfigurationItemDto> currentMap = current.getFeatures().stream()
                .collect(Collectors.toMap(PlanFeatureConfigurationItemDto::getFeatureKey, f -> f));

        List<ConfigurationDiffItemDto> diffs = new ArrayList<>();
        List<String> validationErrors = new ArrayList<>();
        List<String> validationWarnings = new ArrayList<>();

        Map<String, Boolean> proposedEnabledMap = new HashMap<>();
        for (PlanFeatureConfigurationItemDto item : request.getFeatures()) {
            proposedEnabledMap.put(item.getFeatureKey(), Boolean.TRUE.equals(item.getEnabled()));
        }

        for (PlanFeatureConfigurationItemDto proposed : request.getFeatures()) {
            PlanFeatureConfigurationItemDto curr = currentMap.get(proposed.getFeatureKey());
            if (curr == null) {
                validationWarnings.add("Proposed feature '" + proposed.getFeatureKey() + "' is not present in active catalog for this audience.");
                continue;
            }

            if (proposed.getEntitlementType() == null) {
                proposed.setEntitlementType(curr.getEntitlementType());
            }
            if (proposed.getConfigSchemaJson() == null) {
                proposed.setConfigSchemaJson(curr.getConfigSchemaJson());
            }
            if (proposed.getDisplayName() == null) {
                proposed.setDisplayName(curr.getDisplayName());
            }

            // Mandatory protection
            if (Boolean.TRUE.equals(curr.getIsMandatory()) && Boolean.FALSE.equals(proposed.getEnabled())) {
                validationErrors.add("Cannot disable mandatory platform capability: " + curr.getDisplayName() + " (" + curr.getFeatureKey() + ")");
            }

            // Validate schema constraints
            if (Boolean.TRUE.equals(proposed.getEnabled())) {
                validateProposedSchema(proposed, validationErrors);
            }

            // Dependency & Incompatibility checks via FeatureDependencyValidationEngine
            if (Boolean.TRUE.equals(proposed.getEnabled()) && curr.getDependencies() != null) {
                for (String dep : curr.getDependencies()) {
                    Boolean depEnabled = proposedEnabledMap.get(dep);
                    if (depEnabled == null || !depEnabled) {
                        validationErrors.add("Feature '" + curr.getDisplayName() + "' requires dependency '" + dep + "' to be enabled.");
                    }
                }
            }
            if (Boolean.TRUE.equals(proposed.getEnabled()) && curr.getIncompatibilities() != null) {
                for (String inc : curr.getIncompatibilities()) {
                    Boolean incEnabled = proposedEnabledMap.get(inc);
                    if (Boolean.TRUE.equals(incEnabled)) {
                        validationErrors.add("Feature '" + curr.getDisplayName() + "' is incompatible with enabled feature '" + inc + "'.");
                    }
                }
            }

            // Compute change diff
            String changeType = computeChangeType(curr, proposed);
            if (!"UNCHANGED".equals(changeType)) {
                diffs.add(ConfigurationDiffItemDto.builder()
                        .featureKey(proposed.getFeatureKey())
                        .displayName(curr.getDisplayName())
                        .changeType(changeType)
                        .oldValue(formatValue(curr))
                        .newValue(formatValue(proposed))
                        .affectedDependencies(curr.getDependencies())
                        .build());
            }
        }

        int totalChanges = diffs.size();
        String notice = totalChanges > 0
                ? "This change will modify " + totalChanges + " feature setting(s) for plan " + current.getPlanName() + " (" + current.getPlanCode() + "). Active subscribers will immediately observe updated entitlements upon save."
                : "No configuration changes detected.";

        return PlanConfigurationReviewDto.builder()
                .planId(planId)
                .planCode(current.getPlanCode())
                .planName(current.getPlanName())
                .hasChanges(totalChanges > 0)
                .totalChanges(totalChanges)
                .changes(diffs)
                .validationErrors(validationErrors)
                .validationWarnings(validationWarnings)
                .subscribersImpactNotice(notice)
                .build();
    }

    @Override
    @Transactional
    public PlanConfigurationDto savePlanConfiguration(SavePlanConfigurationRequest request, String actor) {
        if (request == null || request.getPlanId() == null) {
            throw new BadRequestException("Save plan configuration request must specify a valid plan ID");
        }

        SubscriptionPlanEntity plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", request.getPlanId()));

        // Optimistic locking / concurrent edit guard
        if (request.getVersion() != null && !request.getVersion().equals(plan.getVersion())) {
            throw new BadRequestException("Plan configuration conflict: Plan has been modified by another administrator (version mismatch: expected "
                    + plan.getVersion() + ", got " + request.getVersion() + "). Please reload the plan to review latest changes.");
        }

        // Run full authoritative validation
        PlanConfigurationReviewDto review = reviewConfigurationChanges(plan.getId(), request);
        if (!review.getValidationErrors().isEmpty()) {
            throw new BadRequestException("Cannot save plan configuration due to validation errors: "
                    + String.join("; ", review.getValidationErrors()));
        }

        Map<String, Object> featureLimitsMap = new LinkedHashMap<>();

        for (PlanFeatureConfigurationItemDto proposed : request.getFeatures()) {
            String key = proposed.getFeatureKey();
            boolean enabled = Boolean.TRUE.equals(proposed.getEnabled());

            Optional<PlanCapabilityEntity> existingOpt = capabilityRepository
                    .findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(plan.getId(), key);

            PlanCapabilityEntity cap;
            if (existingOpt.isPresent()) {
                cap = existingOpt.get();
            } else {
                cap = new PlanCapabilityEntity();
                cap.setPlanId(plan.getId());
                cap.setPlanVersionId(null);
                cap.setFeatureCode(key);
                cap.setCreatedAt(LocalDateTime.now());
            }

            cap.setFeatureName(proposed.getDisplayName());
            EntitlementValueType valType = EntitlementValueType.BOOLEAN;
            if (proposed.getEntitlementType() == EntitlementType.NUMERIC_LIMIT) {
                valType = Boolean.TRUE.equals(proposed.getIsUnlimited()) ? EntitlementValueType.UNLIMITED : EntitlementValueType.NUMERIC;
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

            // Populate JSON snapshot entry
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

        // Update plan snapshot, version & actor
        try {
            plan.setFeatureLimitsJson(objectMapper.writeValueAsString(featureLimitsMap));
        } catch (Exception e) {
            log.warn("Could not serialize featureLimitsJson snapshot for plan {}: {}", plan.getId(), e.getMessage());
        }

        plan.setCurrentVersionNumber(plan.getCurrentVersionNumber() != null ? plan.getCurrentVersionNumber() + 1 : 1);
        plan.setUpdatedBy(StringUtils.hasText(actor) ? actor : "superadmin@hyrrapp.com");
        plan.setUpdatedAt(LocalDateTime.now());

        SubscriptionPlanEntity saved = planRepository.save(plan);
        log.info("Saved plan configuration for plan {} ('{}') version {}", saved.getId(), saved.getCode(), saved.getVersion());

        return getPlanConfiguration(saved.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PlanComparisonDto comparePlans(Long planIdA, Long planIdB) {
        PlanConfigurationDto planA = getPlanConfiguration(planIdA);
        PlanConfigurationDto planB = getPlanConfiguration(planIdB);

        Map<String, PlanFeatureConfigurationItemDto> mapA = planA.getFeatures().stream()
                .collect(Collectors.toMap(PlanFeatureConfigurationItemDto::getFeatureKey, f -> f));
        Map<String, PlanFeatureConfigurationItemDto> mapB = planB.getFeatures().stream()
                .collect(Collectors.toMap(PlanFeatureConfigurationItemDto::getFeatureKey, f -> f));

        Set<String> allKeys = new TreeSet<>();
        allKeys.addAll(mapA.keySet());
        allKeys.addAll(mapB.keySet());

        List<PlanComparisonDto.PlanComparisonItemDto> comparisonItems = new ArrayList<>();

        for (String key : allKeys) {
            PlanFeatureConfigurationItemDto itemA = mapA.get(key);
            PlanFeatureConfigurationItemDto itemB = mapB.get(key);

            String displayName = itemA != null ? itemA.getDisplayName() : (itemB != null ? itemB.getDisplayName() : key);
            FeatureCategory category = itemA != null ? itemA.getCategory() : (itemB != null ? itemB.getCategory() : null);
            EntitlementType type = itemA != null ? itemA.getEntitlementType() : (itemB != null ? itemB.getEntitlementType() : null);

            Boolean aEnabled = itemA != null ? itemA.getEnabled() : false;
            Long aLimit = itemA != null ? itemA.getNumericLimit() : null;
            Boolean aUnlimited = itemA != null ? itemA.getIsUnlimited() : false;

            Boolean bEnabled = itemB != null ? itemB.getEnabled() : false;
            Long bLimit = itemB != null ? itemB.getNumericLimit() : null;
            Boolean bUnlimited = itemB != null ? itemB.getIsUnlimited() : false;

            boolean isIdentical = Objects.equals(aEnabled, bEnabled) &&
                    Objects.equals(aLimit, bLimit) &&
                    Objects.equals(aUnlimited, bUnlimited);

            comparisonItems.add(PlanComparisonDto.PlanComparisonItemDto.builder()
                    .featureKey(key)
                    .displayName(displayName)
                    .category(category)
                    .entitlementType(type)
                    .planAEnabled(aEnabled)
                    .planALimit(aLimit)
                    .planAUnlimited(aUnlimited)
                    .planBEnabled(bEnabled)
                    .planBLimit(bLimit)
                    .planBUnlimited(bUnlimited)
                    .isIdentical(isIdentical)
                    .build());
        }

        return PlanComparisonDto.builder()
                .planA(mapToSummaryDto(planRepository.findById(planIdA).orElseThrow()))
                .planB(mapToSummaryDto(planRepository.findById(planIdB).orElseThrow()))
                .comparisonItems(comparisonItems)
                .build();
    }

    @Override
    @Transactional
    public PlanSummaryDto createPlan(CreatePlanRequest request, String actor) {
        if (request == null) {
            throw new BadRequestException("Create plan request cannot be null");
        }

        String code = request.getCode().trim().toLowerCase();
        if (planRepository.findByCode(code).isPresent()) {
            throw new BadRequestException("Plan with code '" + code + "' already exists");
        }

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .code(code)
                .name(request.getName().trim())
                .description(StringUtils.hasText(request.getDescription()) ? request.getDescription().trim() : null)
                .audience(request.getAudience())
                .billingInterval(request.getBillingInterval())
                .price(request.getPrice())
                .currency(StringUtils.hasText(request.getCurrency()) ? request.getCurrency().trim().toUpperCase() : "INR")
                .trialPeriodDays(request.getTrialPeriodDays() != null ? request.getTrialPeriodDays() : 0)
                .status(PlanStatus.ACTIVE)
                .displayOrder(10)
                .currentVersionNumber(1)
                .featuresJson("[]")
                .featureLimitsJson("{}")
                .createdBy(StringUtils.hasText(actor) ? actor : "superadmin@hyrrapp.com")
                .updatedBy(StringUtils.hasText(actor) ? actor : "superadmin@hyrrapp.com")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        SubscriptionPlanEntity saved = planRepository.save(plan);
        log.info("Created new subscription plan ID {} with code '{}' for audience {}", saved.getId(), saved.getCode(), saved.getAudience());

        // Populate baseline mandatory capabilities for newly created plan
        List<FeatureCatalogDto> mandatoryFeatures = catalogService.listFeatures(
                null,
                saved.getAudience() == PlanAudience.COMPANY ? FeatureAudience.COMPANY : FeatureAudience.INDIVIDUAL_USER,
                FeatureClassification.MANDATORY_PLATFORM,
                FeatureStatus.ACTIVE,
                null
        );

        for (FeatureCatalogDto m : mandatoryFeatures) {
            PlanCapabilityEntity cap = PlanCapabilityEntity.builder()
                    .planId(saved.getId())
                    .featureCode(m.getFeatureKey())
                    .featureName(m.getDisplayName())
                    .valueType(EntitlementValueType.BOOLEAN)
                    .booleanValue(true)
                    .isIncluded(true)
                    .status(PlanCapabilityStatus.ACTIVE)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();
            capabilityRepository.save(cap);
        }

        return mapToSummaryDto(saved);
    }

    @Override
    @Transactional
    public PlanSummaryDto updatePlanStatus(Long planId, PlanStatus status, String actor) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("SubscriptionPlan", "id", planId));

        plan.setStatus(status);
        plan.setUpdatedBy(StringUtils.hasText(actor) ? actor : "superadmin@hyrrapp.com");
        plan.setUpdatedAt(LocalDateTime.now());

        SubscriptionPlanEntity saved = planRepository.save(plan);
        log.info("Updated status for plan {} to {}", planId, status);
        return mapToSummaryDto(saved);
    }

    private void validateProposedSchema(PlanFeatureConfigurationItemDto proposed, List<String> errors) {
        if (proposed.getEntitlementType() == EntitlementType.NUMERIC_LIMIT) {
            boolean isUnlimited = Boolean.TRUE.equals(proposed.getIsUnlimited());
            Long limit = proposed.getNumericLimit();

            if (!isUnlimited && limit == null) {
                errors.add("Feature '" + proposed.getDisplayName() + "' requires a numeric limit value or explicit unlimited selection.");
            } else if (!isUnlimited && limit < 0) {
                errors.add("Feature '" + proposed.getDisplayName() + "' limit cannot be negative (" + limit + ").");
            } else if (StringUtils.hasText(proposed.getConfigSchemaJson())) {
                try {
                    JsonNode schema = objectMapper.readTree(proposed.getConfigSchemaJson());
                    if (isUnlimited) {
                        if (schema.has("allowUnlimited") && !schema.get("allowUnlimited").asBoolean()) {
                            errors.add("Feature '" + proposed.getDisplayName() + "' schema does not permit unlimited quota.");
                        }
                    } else if (limit != null) {
                        if (schema.has("minimum") && limit < schema.get("minimum").asLong()) {
                            errors.add("Feature '" + proposed.getDisplayName() + "' limit " + limit + " is below minimum allowed (" + schema.get("minimum").asLong() + ").");
                        }
                        if (schema.has("maximum") && limit > schema.get("maximum").asLong()) {
                            errors.add("Feature '" + proposed.getDisplayName() + "' limit " + limit + " exceeds maximum allowed (" + schema.get("maximum").asLong() + ").");
                        }
                    }
                } catch (Exception e) {
                    log.warn("Could not parse config schema for feature {}: {}", proposed.getFeatureKey(), e.getMessage());
                }
            }
        }
    }

    private String computeChangeType(PlanFeatureConfigurationItemDto curr, PlanFeatureConfigurationItemDto proposed) {
        boolean currEnabled = Boolean.TRUE.equals(curr.getEnabled());
        boolean propEnabled = Boolean.TRUE.equals(proposed.getEnabled());

        if (!currEnabled && propEnabled) return "ENABLED";
        if (currEnabled && !propEnabled) return "DISABLED";
        if (currEnabled && propEnabled) {
            if (!Objects.equals(curr.getIsUnlimited(), proposed.getIsUnlimited())) {
                return "UNLIMITED_CHANGED";
            }
            if (!Objects.equals(curr.getNumericLimit(), proposed.getNumericLimit())) {
                return "LIMIT_CHANGED";
            }
            if (!Objects.equals(curr.getStructuredConfigJson(), proposed.getStructuredConfigJson())) {
                return "CONFIG_CHANGED";
            }
        }
        return "UNCHANGED";
    }

    private String formatValue(PlanFeatureConfigurationItemDto item) {
        if (!Boolean.TRUE.equals(item.getEnabled())) return "Disabled";
        if (item.getEntitlementType() == EntitlementType.NUMERIC_LIMIT) {
            return Boolean.TRUE.equals(item.getIsUnlimited()) ? "Unlimited" : String.valueOf(item.getNumericLimit());
        }
        if (item.getEntitlementType() == EntitlementType.STRUCTURED_CONFIG) {
            return item.getStructuredConfigJson() != null ? item.getStructuredConfigJson() : "Configured";
        }
        return "Enabled";
    }

    private boolean parseDefaultEnabled(String defaultConfigJson) {
        if (!StringUtils.hasText(defaultConfigJson)) return false;
        try {
            JsonNode node = objectMapper.readTree(defaultConfigJson);
            if (node.isBoolean()) return node.asBoolean();
            if (node.has("enabled")) return node.get("enabled").asBoolean();
        } catch (Exception ignored) {}
        return false;
    }

    private Long parseDefaultNumericLimit(String defaultConfigJson) {
        if (!StringUtils.hasText(defaultConfigJson)) return null;
        try {
            JsonNode node = objectMapper.readTree(defaultConfigJson);
            if (node.isIntegralNumber()) return node.asLong();
            if (node.has("limit") && node.get("limit").isIntegralNumber()) {
                return node.get("limit").asLong();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private boolean parseDefaultIsUnlimited(String defaultConfigJson) {
        if (!StringUtils.hasText(defaultConfigJson)) return false;
        try {
            JsonNode node = objectMapper.readTree(defaultConfigJson);
            if (node.has("isUnlimited")) return node.get("isUnlimited").asBoolean();
        } catch (Exception ignored) {}
        return false;
    }

    @Override
    @Transactional
    public void deletePlanPermanently(Long planId, String actor) {
        deletePlanPermanently(String.valueOf(planId), actor);
    }

    @Override
    @Transactional
    public void deletePlanPermanently(String planIdOrCode, String actor) {
        if (billingService != null) {
            billingService.deletePlanPermanently(planIdOrCode, actor);
            return;
        }
        SubscriptionPlanEntity plan = null;
        try {
            Long numericId = Long.parseLong(planIdOrCode.trim());
            plan = planRepository.findById(numericId).orElse(null);
        } catch (NumberFormatException ignored) {}
        if (plan == null) {
            plan = planRepository.findByCode(planIdOrCode.trim()).orElse(null);
        }
        if (plan == null) {
            throw new ResourceNotFoundException("Subscription plan not found: " + planIdOrCode);
        }
        Long id = plan.getId();
        capabilityRepository.deleteAll(capabilityRepository.findByPlanId(id));
        planRepository.delete(plan);
        planRepository.flush();
    }

    private PlanSummaryDto mapToSummaryDto(SubscriptionPlanEntity plan) {
        List<PlanCapabilityEntity> caps = capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(plan.getId());
        int activeFeatures = (int) caps.stream()
                .filter(c -> Boolean.TRUE.equals(c.getIsIncluded()))
                .count();

        return PlanSummaryDto.builder()
                .id(plan.getId())
                .code(plan.getCode())
                .name(plan.getName())
                .description(plan.getDescription())
                .audience(plan.getAudience())
                .billingInterval(plan.getBillingInterval())
                .price(plan.getPrice())
                .currency(plan.getCurrency())
                .status(plan.getStatus())
                .trialPeriodDays(plan.getTrialPeriodDays())
                .displayOrder(plan.getDisplayOrder())
                .featureCount(activeFeatures)
                .version(plan.getVersion())
                .updatedAt(plan.getUpdatedAt())
                .build();
    }
}
