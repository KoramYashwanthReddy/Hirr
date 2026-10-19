package com.hyrrapp.modules.billing.capability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.capability.dto.*;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionImmutableException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionNotFoundException;
import com.hyrrapp.modules.billing.entity.PlanVersionEntity;
import com.hyrrapp.modules.billing.entity.PlanVersionStatus;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PlanCapabilityServiceImpl implements PlanCapabilityService {

    private final PlanCapabilityRepository planCapabilityRepository;
    private final FeatureDependencyRepository featureDependencyRepository;
    private final BillingFeatureAuditEventRepository auditEventRepository;
    private final PlanVersionRepository planVersionRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<PlanCapabilityDto> getCapabilitiesForPlanVersion(Long planVersionId) {
        if (planVersionId == null) {
            return Collections.emptyList();
        }
        return planCapabilityRepository.findByPlanVersionId(planVersionId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanCapabilityDto> getCapabilitiesForPlan(Long planId) {
        if (planId == null) {
            return Collections.emptyList();
        }
        Optional<PlanVersionEntity> activeVersion = planVersionRepository
                .findFirstByPlanIdAndStatusOrderByVersionNumberDesc(planId, PlanVersionStatus.PUBLISHED);

        if (activeVersion.isPresent()) {
            return getCapabilitiesForPlanVersion(activeVersion.get().getId());
        }

        return planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNull(planId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public PlanCapabilityDto upsertPlanCapability(Long planVersionId, UpsertPlanCapabilityRequest request, String actorEmail) {
        PlanVersionEntity version = planVersionRepository.findById(planVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException("Plan version not found: " + planVersionId));

        if (version.getStatus() == PlanVersionStatus.PUBLISHED) {
            throw new PlanVersionImmutableException("Cannot modify capabilities of a published plan version (" + planVersionId + "). Create a new draft version to modify capabilities.");
        }

        String normalizedCode = request.getFeatureCode().trim().toUpperCase();
        Optional<PlanCapabilityEntity> existingOpt = planCapabilityRepository.findByPlanVersionIdAndFeatureCode(planVersionId, normalizedCode);

        String previousState = null;
        PlanCapabilityEntity entity;

        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            previousState = toJson(mapToDto(entity));
            entity.setFeatureName(request.getFeatureName() != null ? request.getFeatureName() : entity.getFeatureName());
            entity.setValueType(request.getValueType());
            entity.setBooleanValue(request.getBooleanValue());
            entity.setNumericLimit(request.getNumericLimit());
            entity.setIsIncluded(request.getIsIncluded() != null ? request.getIsIncluded() : true);
            entity.setStatus(request.getStatus() != null ? request.getStatus() : PlanCapabilityStatus.ACTIVE);
        } else {
            entity = PlanCapabilityEntity.builder()
                    .planId(version.getPlanId())
                    .planVersionId(planVersionId)
                    .featureCode(normalizedCode)
                    .featureName(request.getFeatureName() != null ? request.getFeatureName() : normalizedCode)
                    .valueType(request.getValueType())
                    .booleanValue(request.getBooleanValue())
                    .numericLimit(request.getNumericLimit())
                    .isIncluded(request.getIsIncluded() != null ? request.getIsIncluded() : true)
                    .status(request.getStatus() != null ? request.getStatus() : PlanCapabilityStatus.ACTIVE)
                    .build();
        }

        PlanCapabilityEntity saved = planCapabilityRepository.save(entity);
        PlanCapabilityDto dto = mapToDto(saved);

        recordAudit(
                normalizedCode,
                existingOpt.isPresent() ? "UPDATE" : "CREATE",
                "PLAN_CAPABILITY",
                saved.getId().toString(),
                actorEmail,
                "Upserted capability for plan version " + planVersionId,
                previousState,
                toJson(dto)
        );

        return dto;
    }

    @Override
    @Transactional
    public void deletePlanCapability(Long planVersionId, String featureCode, String actorEmail) {
        PlanVersionEntity version = planVersionRepository.findById(planVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException("Plan version not found: " + planVersionId));

        if (version.getStatus() == PlanVersionStatus.PUBLISHED) {
            throw new PlanVersionImmutableException("Cannot delete capabilities from a published plan version (" + planVersionId + ").");
        }

        String normalizedCode = featureCode.trim().toUpperCase();
        PlanCapabilityEntity entity = planCapabilityRepository.findByPlanVersionIdAndFeatureCode(planVersionId, normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("PlanCapability", "featureCode", normalizedCode));

        String previousState = toJson(mapToDto(entity));
        planCapabilityRepository.delete(entity);

        recordAudit(
                normalizedCode,
                "DELETE",
                "PLAN_CAPABILITY",
                entity.getId().toString(),
                actorEmail,
                "Deleted capability from plan version " + planVersionId,
                previousState,
                null
        );
    }

    @Override
    @Transactional
    public List<PlanCapabilityDto> cloneCapabilities(Long sourceVersionId, Long targetVersionId, String actorEmail) {
        List<PlanCapabilityEntity> sourceCaps = planCapabilityRepository.findByPlanVersionId(sourceVersionId);
        if (sourceCaps.isEmpty()) {
            return Collections.emptyList();
        }

        PlanVersionEntity targetVersion = planVersionRepository.findById(targetVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException("Target plan version not found: " + targetVersionId));

        if (targetVersion.getStatus() == PlanVersionStatus.PUBLISHED) {
            throw new PlanVersionImmutableException("Cannot clone capabilities into a published plan version.");
        }

        List<PlanCapabilityEntity> clonedList = new ArrayList<>();
        for (PlanCapabilityEntity src : sourceCaps) {
            PlanCapabilityEntity copy = PlanCapabilityEntity.builder()
                    .planId(targetVersion.getPlanId())
                    .planVersionId(targetVersionId)
                    .featureCode(src.getFeatureCode())
                    .featureName(src.getFeatureName())
                    .valueType(src.getValueType())
                    .booleanValue(src.getBooleanValue())
                    .numericLimit(src.getNumericLimit())
                    .isIncluded(src.getIsIncluded())
                    .status(PlanCapabilityStatus.DRAFT)
                    .build();
            clonedList.add(copy);
        }

        List<PlanCapabilityEntity> savedList = planCapabilityRepository.saveAll(clonedList);

        recordAudit(
                "BATCH_CLONE",
                "CLONE",
                "PLAN_CAPABILITY",
                targetVersionId.toString(),
                actorEmail,
                "Cloned " + savedList.size() + " capabilities from version " + sourceVersionId + " to version " + targetVersionId,
                null,
                toJson(savedList.stream().map(this::mapToDto).collect(Collectors.toList()))
        );

        return savedList.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureDependencyDto> getAllDependencies() {
        return featureDependencyRepository.findAll().stream()
                .map(this::mapToDependencyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureDependencyDto> getDependenciesForFeature(String featureCode) {
        if (featureCode == null || featureCode.isBlank()) {
            return Collections.emptyList();
        }
        return featureDependencyRepository.findByFeatureCode(featureCode.trim().toUpperCase()).stream()
                .map(this::mapToDependencyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public FeatureDependencyDto addDependency(CreateFeatureDependencyRequest request, String actorEmail) {
        String code = request.getFeatureCode().trim().toUpperCase();
        String depCode = request.getDependsOnFeatureCode().trim().toUpperCase();

        if (code.equalsIgnoreCase(depCode)) {
            throw new BadRequestException("Self-dependency is invalid: feature '" + code + "' cannot depend on itself.");
        }

        // Cycle detection: check if depCode already reaches code directly or transitively
        if (detectCycle(depCode, code)) {
            throw new BadRequestException("Cyclic dependency detected: adding '" + code + " -> " + depCode + "' would create an illegal circular dependency.");
        }

        Optional<FeatureDependencyEntity> existing = featureDependencyRepository.findByFeatureCodeAndDependsOnFeatureCode(code, depCode);
        FeatureDependencyEntity entity;
        String action;
        String prevState = null;

        if (existing.isPresent()) {
            entity = existing.get();
            prevState = toJson(mapToDependencyDto(entity));
            entity.setDependencyType(request.getDependencyType());
            entity.setIsActive(true);
            action = "UPDATE";
        } else {
            entity = FeatureDependencyEntity.builder()
                    .featureCode(code)
                    .dependsOnFeatureCode(depCode)
                    .dependencyType(request.getDependencyType())
                    .isActive(true)
                    .build();
            action = "CREATE";
        }

        FeatureDependencyEntity saved = featureDependencyRepository.save(entity);
        FeatureDependencyDto dto = mapToDependencyDto(saved);

        recordAudit(
                code,
                action,
                "DEPENDENCY",
                saved.getId().toString(),
                actorEmail,
                "Configured dependency: " + code + " -> " + depCode + " (" + request.getDependencyType() + ")",
                prevState,
                toJson(dto)
        );

        return dto;
    }

    @Override
    @Transactional
    public void removeDependency(Long dependencyId, String actorEmail) {
        FeatureDependencyEntity entity = featureDependencyRepository.findById(dependencyId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureDependency", "id", dependencyId));

        String prevState = toJson(mapToDependencyDto(entity));
        entity.setIsActive(false);
        featureDependencyRepository.save(entity);

        recordAudit(
                entity.getFeatureCode(),
                "DEACTIVATE",
                "DEPENDENCY",
                dependencyId.toString(),
                actorEmail,
                "Deactivated dependency: " + entity.getFeatureCode() + " -> " + entity.getDependsOnFeatureCode(),
                prevState,
                null
        );
    }

    @Override
    @Transactional
    public void emergencyDisableFeature(EmergencyDisableFeatureRequest request, String actorEmail) {
        String key = request.getFeatureKey().trim();

        // 1. Disable operational flag if exists
        featureFlagRepository.findByFlagKey(key).ifPresent(flag -> {
            flag.setEnabled(false);
            flag.setStatus(FeatureFlagStatus.DISABLED);
            featureFlagRepository.save(flag);
            log.warn("EMERGENCY KILL-SWITCH: FeatureFlag '{}' disabled operationally by {}", key, actorEmail);
        });

        // 2. Audit emergency kill-switch
        recordAudit(
                key,
                "EMERGENCY_DISABLE",
                "KILL_SWITCH",
                key,
                actorEmail,
                request.getReason(),
                null,
                "{\"emergencyDisabled\": true, \"reason\": \"" + request.getReason() + "\"}"
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingFeatureAuditEventEntity> getAuditHistory(String featureKey) {
        if (featureKey == null || featureKey.isBlank()) {
            return auditEventRepository.findAllByOrderByCreatedAtDesc();
        }
        return auditEventRepository.findByFeatureKeyOrderByCreatedAtDesc(featureKey.trim().toUpperCase());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingFeatureAuditEventEntity> getAuditHistoryPaged(String featureKey, Pageable pageable) {
        if (featureKey == null || featureKey.isBlank()) {
            return auditEventRepository.findAllByOrderByCreatedAtDesc(pageable);
        }
        return auditEventRepository.findByFeatureKeyOrderByCreatedAtDesc(featureKey.trim().toUpperCase(), pageable);
    }

    private boolean detectCycle(String startNode, String targetNode) {
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new LinkedList<>();
        queue.add(startNode);
        visited.add(startNode);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            if (current.equalsIgnoreCase(targetNode)) {
                return true;
            }
            List<FeatureDependencyEntity> outgoing = featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(current);
            for (FeatureDependencyEntity dep : outgoing) {
                String next = dep.getDependsOnFeatureCode();
                if (next.equalsIgnoreCase(targetNode)) {
                    return true;
                }
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return false;
    }

    private void recordAudit(
            String featureKey,
            String action,
            String targetType,
            String targetId,
            String actorEmail,
            String reason,
            String previousStateJson,
            String newStateJson
    ) {
        try {
            BillingFeatureAuditEventEntity audit = BillingFeatureAuditEventEntity.builder()
                    .featureKey(featureKey)
                    .action(action)
                    .targetType(targetType)
                    .targetId(targetId)
                    .actorEmail(actorEmail != null ? actorEmail : "system")
                    .reason(reason)
                    .previousStateJson(previousStateJson)
                    .newStateJson(newStateJson)
                    .build();
            auditEventRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to persist feature audit event: {}", e.getMessage(), e);
        }
    }

    private PlanCapabilityDto mapToDto(PlanCapabilityEntity entity) {
        return PlanCapabilityDto.builder()
                .id(entity.getId())
                .planId(entity.getPlanId())
                .planVersionId(entity.getPlanVersionId())
                .featureCode(entity.getFeatureCode())
                .featureName(entity.getFeatureName())
                .valueType(entity.getValueType())
                .booleanValue(entity.getBooleanValue())
                .numericLimit(entity.getNumericLimit())
                .isIncluded(entity.getIsIncluded())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private FeatureDependencyDto mapToDependencyDto(FeatureDependencyEntity entity) {
        return FeatureDependencyDto.builder()
                .id(entity.getId())
                .featureCode(entity.getFeatureCode())
                .dependsOnFeatureCode(entity.getDependsOnFeatureCode())
                .dependencyType(entity.getDependencyType())
                .isActive(entity.getIsActive())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return null;
        }
    }
}
