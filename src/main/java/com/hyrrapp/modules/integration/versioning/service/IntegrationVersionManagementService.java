package com.hyrrapp.modules.integration.versioning.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.ConfigValidationResultDto;
import com.hyrrapp.modules.integration.environment.dto.RollbackConfigRequest;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigAuditService;
import com.hyrrapp.modules.integration.environment.service.IntegrationConfigValidationEngine;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.versioning.dto.CreateVersionRequest;
import com.hyrrapp.modules.integration.versioning.dto.VersionDetailDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.model.CompatibilityAssessmentStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationVersionManagementService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationConfigValidationEngine validationEngine;
    private final IntegrationConfigAuditService auditService;
    private final IntegrationVersionComparisonService comparisonService;
    private final IntegrationRiskAssessmentService riskAssessmentService;
    private final IntegrationChangeApprovalService approvalService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<VersionDetailDto> getVersionHistory(UserPrincipal principal, Long environmentId, Long instanceId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        List<IntegrationEnvironmentConfig> configs = configRepository
                .findByEnvironmentIdAndInstanceIdOrderByConfigVersionDesc(env.getId(), inst.getId());

        return configs.stream().map(c -> toDetailDto(c, env, inst)).toList();
    }

    @Transactional(readOnly = true)
    public VersionDetailDto getVersionDetail(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration version not found: " + configId));

        if (!config.getEnvironmentId().equals(env.getId())) {
            throw new BadRequestException("Configuration does not belong to specified environment");
        }

        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + config.getInstanceId()));

        return toDetailDto(config, env, inst);
    }

    @Transactional
    public VersionDetailDto createVersionRevision(UserPrincipal principal, Long environmentId, CreateVersionRequest request) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = instanceRepository.findById(request.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + request.getInstanceId()));

        Integer maxVersion = configRepository.findMaxVersion(env.getId(), inst.getId());
        int nextVersion = (maxVersion != null ? maxVersion : 0) + 1;

        String configJson = serializeConfigData(request.getConfigData());
        String checksum = approvalService.calculateChecksum(configJson, request.getCredentialReference());

        // Assess risk against current active
        Optional<IntegrationEnvironmentConfig> currentActive = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(env.getId(), inst.getId());

        Map<String, Object> currentMap = request.getConfigData() != null ? request.getConfigData() : new HashMap<>();
        Map<String, Object> prevMap = currentActive.map(c -> comparisonService.parseMap(c.getConfigData())).orElse(new HashMap<>());
        var diffs = comparisonService.computeFieldDifferences(prevMap, currentMap);

        var assessment = riskAssessmentService.assessRisk(
                currentActive.map(IntegrationEnvironmentConfig::getCredentialReference).orElse(null),
                request.getCredentialReference(),
                prevMap,
                currentMap,
                diffs,
                env.isProduction()
        );

        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .environmentId(env.getId())
                .instanceId(inst.getId())
                .configStatus(ConfigLifecycleStatus.DRAFT)
                .validationStatus(ConfigValidationStatus.PENDING)
                .configVersion(nextVersion)
                .parentConfigId(request.getParentConfigId() != null ? request.getParentConfigId() :
                        currentActive.map(IntegrationEnvironmentConfig::getId).orElse(null))
                .changeSummary(request.getChangeSummary() != null ? request.getChangeSummary() : "Revision v" + nextVersion)
                .changeClassification(assessment.classification())
                .riskLevel(assessment.riskLevel())
                .approvalStatus(assessment.requiresApproval() ? ChangeApprovalStatus.DRAFT : ChangeApprovalStatus.NOT_REQUIRED)
                .configChecksum(checksum)
                .compatibilityStatus(CompatibilityAssessmentStatus.VALIDATED)
                .configData(configJson)
                .credentialReference(request.getCredentialReference())
                .isActive(false)
                .createdBy(principal.getEmail())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        IntegrationEnvironmentConfig saved = configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_CREATED,
                env.getId(), inst.getId(), saved.getId(), null,
                "Created immutable configuration version " + nextVersion + " (Risk: " + assessment.riskLevel() + ")", "SUCCESS");

        return toDetailDto(saved, env, inst);
    }

    @Transactional
    public VersionDetailDto activateVersion(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration version not found: " + configId));

        if (!config.getEnvironmentId().equals(env.getId())) {
            throw new BadRequestException("Configuration does not belong to specified environment");
        }

        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + config.getInstanceId()));

        // 1. Check approval requirements
        boolean approvalRequired = env.isProduction() ||
                ChangeRiskLevel.HIGH.equals(config.getRiskLevel()) ||
                ChangeRiskLevel.CRITICAL.equals(config.getRiskLevel());

        if (approvalRequired && !ChangeApprovalStatus.APPROVED.equals(config.getApprovalStatus())) {
            throw new BadRequestException("Cannot activate version " + config.getConfigVersion() + " in " + env.getName() +
                    ": Formal review approval is required prior to activation. Current approval status: " + config.getApprovalStatus());
        }

        // 2. Validate configuration if not already validated
        if (ConfigValidationStatus.PENDING.equals(config.getValidationStatus()) || config.getLastValidatedAt() == null) {
            ConfigValidationResultDto valResult = validationEngine.validate(env, inst, config, principal.getEmail());
            config.setValidationStatus(valResult.getResult());
            config.setValidationSummary(valResult.getSummary());
            config.setLastValidatedAt(LocalDateTime.now());
            if (ConfigValidationStatus.INVALID.equals(valResult.getResult()) || ConfigValidationStatus.BLOCKED.equals(valResult.getResult())) {
                configRepository.save(config);
                throw new BadRequestException("Cannot activate invalid version: " + valResult.getSummary());
            }
        } else if (ConfigValidationStatus.INVALID.equals(config.getValidationStatus()) || ConfigValidationStatus.BLOCKED.equals(config.getValidationStatus())) {
            throw new BadRequestException("Cannot activate version with validation status: " + config.getValidationStatus());
        }

        // 3. Atomically deactivate currently active version
        configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(env.getId(), inst.getId())
                .ifPresent(curr -> {
                    curr.setActive(false);
                    curr.setConfigStatus(ConfigLifecycleStatus.DEACTIVATED);
                    curr.setUpdatedAt(LocalDateTime.now());
                    configRepository.save(curr);

                    auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_DEACTIVATED,
                            env.getId(), inst.getId(), curr.getId(), null,
                            "Deactivated version " + curr.getConfigVersion() + " in favor of version " + config.getConfigVersion(), "SUCCESS");
                });

        // 4. Activate target version
        config.setActive(true);
        config.setConfigStatus(ConfigLifecycleStatus.ACTIVE);
        config.setActivatedAt(LocalDateTime.now());
        config.setActivatedBy(principal.getEmail());
        config.setUpdatedBy(principal.getEmail());
        config.setUpdatedAt(LocalDateTime.now());

        IntegrationEnvironmentConfig activated = configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_ACTIVATED,
                env.getId(), inst.getId(), activated.getId(), null,
                "Activated version " + activated.getConfigVersion() + " into " + env.getName(), "SUCCESS");

        return toDetailDto(activated, env, inst);
    }

    @Transactional
    public VersionDetailDto rollbackVersion(UserPrincipal principal, Long environmentId, Long instanceId, RollbackConfigRequest request) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        IntegrationEnvironmentConfig targetOld = configRepository
                .findByEnvironmentIdAndInstanceIdAndConfigVersion(env.getId(), inst.getId(), request.getTargetVersion())
                .orElseThrow(() -> new ResourceNotFoundException("Target rollback version " + request.getTargetVersion() + " not found"));

        Integer maxVersion = configRepository.findMaxVersion(env.getId(), inst.getId());
        int nextVersion = (maxVersion != null ? maxVersion : 0) + 1;

        String checksum = approvalService.calculateChecksum(targetOld.getConfigData(), targetOld.getCredentialReference());

        // Create a new version representing the rolled-back state
        IntegrationEnvironmentConfig newConfig = IntegrationEnvironmentConfig.builder()
                .environmentId(env.getId())
                .instanceId(inst.getId())
                .configStatus(ConfigLifecycleStatus.ACTIVE)
                .validationStatus(ConfigValidationStatus.VALID)
                .configVersion(nextVersion)
                .parentConfigId(targetOld.getId())
                .changeSummary("Rollback to version " + request.getTargetVersion() + (request.getReason() != null ? ": " + request.getReason() : ""))
                .changeClassification(com.hyrrapp.modules.integration.versioning.model.ChangeClassification.CONFIGURATION_CHANGE)
                .riskLevel(ChangeRiskLevel.MEDIUM)
                .approvalStatus(ChangeApprovalStatus.NOT_REQUIRED)
                .configChecksum(checksum)
                .compatibilityStatus(CompatibilityAssessmentStatus.VALIDATED)
                .configData(targetOld.getConfigData())
                .credentialReference(targetOld.getCredentialReference())
                .lastValidatedAt(LocalDateTime.now())
                .validationSummary("Restored from version " + request.getTargetVersion() + " (Rollback)")
                .isActive(true)
                .activatedAt(LocalDateTime.now())
                .activatedBy(principal.getEmail())
                .createdBy(principal.getEmail())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        // Deactivate current active
        configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(env.getId(), inst.getId())
                .ifPresent(curr -> {
                    curr.setActive(false);
                    curr.setConfigStatus(ConfigLifecycleStatus.DEACTIVATED);
                    curr.setUpdatedAt(LocalDateTime.now());
                    configRepository.save(curr);
                });

        IntegrationEnvironmentConfig saved = configRepository.save(newConfig);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_ROLLBACK,
                env.getId(), inst.getId(), saved.getId(), null,
                "Rolled back to settings from version " + request.getTargetVersion() + ". New active revision: v" + nextVersion, "SUCCESS");

        return toDetailDto(saved, env, inst);
    }

    private VersionDetailDto toDetailDto(IntegrationEnvironmentConfig c, IntegrationEnvironment env, IntegrationInstance inst) {
        Integer parentVersion = null;
        if (c.getParentConfigId() != null) {
            parentVersion = configRepository.findById(c.getParentConfigId())
                    .map(IntegrationEnvironmentConfig::getConfigVersion).orElse(null);
        }

        boolean requiresApproval = env.isProduction() ||
                ChangeRiskLevel.HIGH.equals(c.getRiskLevel()) ||
                ChangeRiskLevel.CRITICAL.equals(c.getRiskLevel());

        return VersionDetailDto.builder()
                .id(c.getId())
                .environmentId(env.getId())
                .environmentKey(env.getEnvKey())
                .environmentName(env.getName())
                .instanceId(inst.getId())
                .instanceName(inst.getName())
                .providerId(inst.getProviderId())
                .configVersion(c.getConfigVersion())
                .parentConfigId(c.getParentConfigId())
                .parentConfigVersion(parentVersion)
                .configStatus(c.getConfigStatus())
                .validationStatus(c.getValidationStatus())
                .approvalStatus(c.getApprovalStatus())
                .changeClassification(c.getChangeClassification())
                .riskLevel(c.getRiskLevel())
                .changeSummary(c.getChangeSummary())
                .configChecksum(c.getConfigChecksum())
                .compatibilityStatus(c.getCompatibilityStatus())
                .sanitizedConfigData(comparisonService.sanitizeMap(comparisonService.parseMap(c.getConfigData())))
                .credentialReference(c.getCredentialReference())
                .isActive(c.isActive())
                .activatedAt(c.getActivatedAt())
                .activatedBy(c.getActivatedBy())
                .createdBy(c.getCreatedBy())
                .createdAt(c.getCreatedAt())
                .updatedBy(c.getUpdatedBy())
                .updatedAt(c.getUpdatedAt())
                .version(c.getVersion())
                .requiresApproval(requiresApproval)
                .build();
    }

    private String serializeConfigData(Map<String, Object> map) {
        if (map == null || map.isEmpty()) return "{}";
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception ex) {
            throw new BadRequestException("Invalid configuration JSON data: " + ex.getMessage());
        }
    }
}
