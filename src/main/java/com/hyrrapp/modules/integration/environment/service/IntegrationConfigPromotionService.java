package com.hyrrapp.modules.integration.environment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.*;
import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigPromotionRecord;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.model.PromotionStatus;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigPromotionRecordRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationConfigPromotionService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentConfigService configService;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationConfigPromotionRecordRepository promotionRecordRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationConfigValidationEngine validationEngine;
    private final IntegrationConfigAuditService auditService;
    private final IntegrationOwnershipService ownershipService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public PromotionPreviewResponse previewPromotion(UserPrincipal principal, PromotionPreviewRequest request) {
        IntegrationEnvironment sourceEnv = environmentService.findAndAuthorize(principal, request.getSourceEnvId());
        IntegrationEnvironment targetEnv = environmentService.findAndAuthorize(principal, request.getTargetEnvId());
        IntegrationInstance inst = findAndAuthorizeInstance(principal, request.getInstanceId());

        if (sourceEnv.getId().equals(targetEnv.getId())) {
            throw new BadRequestException("Source and target environments cannot be the same");
        }

        // Get source active config
        Optional<IntegrationEnvironmentConfig> sourceActiveOpt = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(sourceEnv.getId(), inst.getId());

        if (sourceActiveOpt.isEmpty()) {
            return PromotionPreviewResponse.builder()
                    .sourceEnvId(sourceEnv.getId())
                    .sourceEnvKey(sourceEnv.getEnvKey())
                    .sourceEnvName(sourceEnv.getName())
                    .targetEnvId(targetEnv.getId())
                    .targetEnvKey(targetEnv.getEnvKey())
                    .targetEnvName(targetEnv.getName())
                    .targetIsProduction(targetEnv.isProduction())
                    .instanceId(inst.getId())
                    .instanceName(inst.getName())
                    .providerId(inst.getProviderId())
                    .promotionAllowed(false)
                    .eligibilityReason("No active configuration found in source environment '" + sourceEnv.getName() + "'.")
                    .blockingErrors(List.of("Source environment must have an active configuration to promote."))
                    .build();
        }

        IntegrationEnvironmentConfig sourceConfig = sourceActiveOpt.get();
        Optional<IntegrationEnvironmentConfig> targetActiveOpt = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(targetEnv.getId(), inst.getId());

        List<String> blockingErrors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // Validate instance status
        if (IntegrationLifecycleState.DECOMMISSIONED.equals(inst.getStatus())) {
            blockingErrors.add("Integration instance is decommissioned and cannot be promoted.");
        }
        if (!inst.isEnabled()) {
            warnings.add("Integration instance is currently disabled. Configuration can be promoted but instance remains paused.");
        }

        // Validate promotion pipeline progression (e.g. dev -> test -> staging -> prod)
        if (sourceEnv.getOrderIndex() > targetEnv.getOrderIndex()) {
            warnings.add("Reverse promotion detected: promoting from a downstream environment (" + sourceEnv.getName() +
                    ") to an upstream environment (" + targetEnv.getName() + "). Verify this is intended.");
        }

        // Production target checks
        if (targetEnv.isProduction()) {
            if (!isPrivilegedRole(principal)) {
                blockingErrors.add("Promoting configurations to Production requires COMPANY_OWNER or SUPER_ADMIN role.");
            }
            warnings.add("Target environment is PRODUCTION. Explicit confirmation and environment-specific credentials are mandatory.");
        }

        // Build proposed target configuration
        Map<String, Object> sourceMap = parseConfigData(sourceConfig.getConfigData());
        Map<String, Object> proposedTargetMap = new LinkedHashMap<>(sourceMap);

        // Sanitize for diff display
        Map<String, Object> targetActiveMap = targetActiveOpt
                .map(c -> configService.sanitizeMap(parseConfigData(c.getConfigData())))
                .orElse(new HashMap<>());
        Map<String, Object> sanitizedProposedMap = configService.sanitizeMap(proposedTargetMap);

        List<ConfigPreviewDiffDto.FieldDiffDto> plannedChanges = configService.computeDiff(targetActiveMap, sanitizedProposedMap);

        // Simulated validation of proposed target configuration
        IntegrationEnvironmentConfig simulatedConfig = IntegrationEnvironmentConfig.builder()
                .id(0L)
                .environmentId(targetEnv.getId())
                .instanceId(inst.getId())
                .configData(serializeConfigData(proposedTargetMap))
                .credentialReference(targetActiveOpt.map(IntegrationEnvironmentConfig::getCredentialReference).orElse(null))
                .build();

        ConfigValidationStatus simStatus = ConfigValidationStatus.VALID;
        try {
            var valResult = validationEngine.validate(targetEnv, inst, simulatedConfig, "SYSTEM_PREVIEW");
            simStatus = valResult.getResult();
            if (ConfigValidationStatus.BLOCKED.equals(simStatus) || ConfigValidationStatus.INVALID.equals(simStatus)) {
                blockingErrors.add("Target validation check failed: " + valResult.getSummary());
            } else if (ConfigValidationStatus.WARNING.equals(simStatus)) {
                warnings.add("Target validation warning: " + valResult.getSummary());
            }
        } catch (Exception ex) {
            warnings.add("Validation simulation note: " + ex.getMessage());
        }

        boolean allowed = blockingErrors.isEmpty();
        String reason = allowed
                ? "Configuration is eligible for promotion into " + targetEnv.getName() + "."
                : "Promotion is blocked due to validation or permission policy violations.";

        return PromotionPreviewResponse.builder()
                .sourceEnvId(sourceEnv.getId())
                .sourceEnvKey(sourceEnv.getEnvKey())
                .sourceEnvName(sourceEnv.getName())
                .targetEnvId(targetEnv.getId())
                .targetEnvKey(targetEnv.getEnvKey())
                .targetEnvName(targetEnv.getName())
                .targetIsProduction(targetEnv.isProduction())
                .instanceId(inst.getId())
                .instanceName(inst.getName())
                .providerId(inst.getProviderId())
                .sourceConfigId(sourceConfig.getId())
                .sourceConfigVersion(sourceConfig.getConfigVersion())
                .targetHasActiveConfig(targetActiveOpt.isPresent())
                .targetCurrentVersion(targetActiveOpt.map(IntegrationEnvironmentConfig::getConfigVersion).orElse(null))
                .promotionAllowed(allowed)
                .eligibilityReason(reason)
                .targetValidationResult(simStatus)
                .blockingErrors(blockingErrors)
                .warnings(warnings)
                .plannedChanges(plannedChanges)
                .sanitizedProposedTargetConfig(sanitizedProposedMap)
                .targetCredentialReferenceStrategy(targetActiveOpt.isPresent() ? "PRESERVE_EXISTING_TARGET_CREDENTIAL" : "NEW_TARGET_CREDENTIAL_REQUIRED")
                .build();
    }

    @Transactional
    public PromotionResultDto executePromotion(UserPrincipal principal, ExecutePromotionRequest request) {
        IntegrationEnvironment sourceEnv = environmentService.findAndAuthorize(principal, request.getSourceEnvId());
        IntegrationEnvironment targetEnv = environmentService.findAndAuthorize(principal, request.getTargetEnvId());
        IntegrationInstance inst = findAndAuthorizeInstance(principal, request.getInstanceId());

        if (sourceEnv.getId().equals(targetEnv.getId())) {
            throw new BadRequestException("Source and target environments cannot be the same");
        }

        // Production policy enforcement
        if (targetEnv.isProduction()) {
            if (!isPrivilegedRole(principal)) {
                auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_ACCESS_DENIED,
                        targetEnv.getId(), inst.getId(), null, null,
                        "Unauthorized promotion attempt to production by user " + principal.getEmail(), "DENIED");
                throw new AccessDeniedException("Promoting to Production requires SUPER_ADMIN or COMPANY_OWNER role.");
            }
            if (!Boolean.TRUE.equals(request.getConfirmProductionPromotion())) {
                throw new BadRequestException("Explicit confirmation flag 'confirmProductionPromotion' is required when promoting to Production.");
            }
        }

        IntegrationEnvironmentConfig sourceConfig = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(sourceEnv.getId(), inst.getId())
                .orElseThrow(() -> new BadRequestException("No active configuration found in source environment '" + sourceEnv.getName() + "'."));

        Optional<IntegrationEnvironmentConfig> targetActiveOpt = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(targetEnv.getId(), inst.getId());

        // Prepare target config data: merge source config with targetOverrides
        Map<String, Object> targetData = parseConfigData(sourceConfig.getConfigData());
        if (request.getTargetOverrides() != null && !request.getTargetOverrides().isEmpty()) {
            targetData.putAll(request.getTargetOverrides());
        }

        // Determine target credential reference: never blindly copy dev credentials to prod or prod to dev!
        String targetCredRef = request.getTargetCredentialReference();
        if (targetCredRef == null || targetCredRef.isBlank()) {
            // Preserve target's existing credential reference if present
            targetCredRef = targetActiveOpt.map(IntegrationEnvironmentConfig::getCredentialReference).orElse(null);
        }

        Integer maxTargetVersion = configRepository.findMaxVersion(targetEnv.getId(), inst.getId());
        int nextTargetVersion = (maxTargetVersion != null ? maxTargetVersion : 0) + 1;

        // Construct target config entity
        IntegrationEnvironmentConfig newTargetConfig = IntegrationEnvironmentConfig.builder()
                .environmentId(targetEnv.getId())
                .instanceId(inst.getId())
                .configStatus(ConfigLifecycleStatus.VALIDATING)
                .validationStatus(ConfigValidationStatus.PENDING)
                .configVersion(nextTargetVersion)
                .configData(serializeConfigData(targetData))
                .credentialReference(targetCredRef)
                .isActive(false)
                .createdBy(principal.getEmail())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        IntegrationEnvironmentConfig savedDraft = configRepository.save(newTargetConfig);

        // Validate proposed configuration against target environment rules
        var valResult = validationEngine.validate(targetEnv, inst, savedDraft, principal.getEmail());

        if (ConfigValidationStatus.BLOCKED.equals(valResult.getResult()) || ConfigValidationStatus.INVALID.equals(valResult.getResult())) {
            // Record failure in promotion log
            IntegrationConfigPromotionRecord failRecord = IntegrationConfigPromotionRecord.builder()
                    .sourceEnvId(sourceEnv.getId())
                    .targetEnvId(targetEnv.getId())
                    .instanceId(inst.getId())
                    .sourceConfigId(sourceConfig.getId())
                    .targetConfigId(savedDraft.getId())
                    .status(PromotionStatus.FAILED)
                    .validationResult(valResult.getResult())
                    .failureReason("Target validation failed: " + valResult.getSummary())
                    .promotedBy(principal.getEmail())
                    .createdAt(LocalDateTime.now())
                    .completedAt(LocalDateTime.now())
                    .build();
            promotionRecordRepository.save(failRecord);

            auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_PROMOTION_FAILED,
                    targetEnv.getId(), inst.getId(), savedDraft.getId(), failRecord.getId(),
                    "Promotion failed due to target validation failure: " + valResult.getSummary(), "FAILURE");

            throw new BadRequestException("Promotion blocked: target environment validation failed (" + valResult.getSummary() + ")");
        }

        // Deactivate previous active target config
        targetActiveOpt.ifPresent(curr -> {
            curr.setActive(false);
            curr.setConfigStatus(ConfigLifecycleStatus.DEACTIVATED);
            curr.setUpdatedAt(LocalDateTime.now());
            configRepository.save(curr);
        });

        // Activate new target config
        savedDraft.setActive(true);
        savedDraft.setConfigStatus(ConfigLifecycleStatus.ACTIVE);
        savedDraft.setValidationStatus(valResult.getResult());
        savedDraft.setValidationSummary(valResult.getSummary());
        savedDraft.setLastValidatedAt(LocalDateTime.now());
        savedDraft.setActivatedAt(LocalDateTime.now());
        savedDraft.setActivatedBy(principal.getEmail());
        savedDraft.setUpdatedBy(principal.getEmail());
        savedDraft.setUpdatedAt(LocalDateTime.now());

        IntegrationEnvironmentConfig activeTarget = configRepository.save(savedDraft);

        String changeSummary = "Promoted from " + sourceEnv.getName() + " (v" + sourceConfig.getConfigVersion() +
                ") to " + targetEnv.getName() + " (v" + nextTargetVersion + ")";

        IntegrationConfigPromotionRecord promRecord = IntegrationConfigPromotionRecord.builder()
                .sourceEnvId(sourceEnv.getId())
                .targetEnvId(targetEnv.getId())
                .instanceId(inst.getId())
                .sourceConfigId(sourceConfig.getId())
                .targetConfigId(activeTarget.getId())
                .status(PromotionStatus.COMPLETED)
                .validationResult(valResult.getResult())
                .changeSummary(changeSummary)
                .promotedBy(principal.getEmail())
                .createdAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();

        IntegrationConfigPromotionRecord savedProm = promotionRecordRepository.save(promRecord);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_PROMOTION_COMPLETED,
                targetEnv.getId(), inst.getId(), activeTarget.getId(), savedProm.getId(),
                changeSummary, "SUCCESS");

        return PromotionResultDto.builder()
                .promotionId(savedProm.getId())
                .sourceEnvId(sourceEnv.getId())
                .targetEnvId(targetEnv.getId())
                .instanceId(inst.getId())
                .targetConfigId(activeTarget.getId())
                .targetConfigVersion(activeTarget.getConfigVersion())
                .status(PromotionStatus.COMPLETED)
                .validationResult(valResult.getResult())
                .changeSummary(changeSummary)
                .promotedBy(principal.getEmail())
                .completedAt(savedProm.getCompletedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<PromotionResultDto> listPromotionsForInstance(UserPrincipal principal, Long instanceId) {
        findAndAuthorizeInstance(principal, instanceId);
        return promotionRecordRepository.findByInstanceIdOrderByCreatedAtDesc(instanceId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<PromotionResultDto> listPromotions(UserPrincipal principal, Pageable pageable) {
        return promotionRecordRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toDto);
    }

    private boolean isPrivilegedRole(UserPrincipal principal) {
        if (principal == null || principal.getRole() == null) return false;
        String roleName = principal.getRole().name();
        return "SUPER_ADMIN".equalsIgnoreCase(roleName) || "COMPANY_OWNER".equalsIgnoreCase(roleName);
    }

    private IntegrationInstance findAndAuthorizeInstance(UserPrincipal principal, Long instanceId) {
        IntegrationInstance inst = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));
        ownershipService.verifyAccess(principal, inst, com.hyrrapp.modules.integration.model.IntegrationCapability.CONFIGURE_INTEGRATION);
        return inst;
    }

    private String serializeConfigData(Map<String, Object> data) {
        if (data == null || data.isEmpty()) return "{}";
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Map<String, Object> parseConfigData(String json) {
        if (json == null || json.isBlank()) return new HashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private PromotionResultDto toDto(IntegrationConfigPromotionRecord record) {
        return PromotionResultDto.builder()
                .promotionId(record.getId())
                .sourceEnvId(record.getSourceEnvId())
                .targetEnvId(record.getTargetEnvId())
                .instanceId(record.getInstanceId())
                .sourceConfigId(record.getSourceConfigId())
                .targetConfigId(record.getTargetConfigId())
                .status(record.getStatus())
                .validationResult(record.getValidationResult())
                .changeSummary(record.getChangeSummary())
                .failureReason(record.getFailureReason())
                .promotedBy(record.getPromotedBy())
                .completedAt(record.getCompletedAt())
                .build();
    }
}
