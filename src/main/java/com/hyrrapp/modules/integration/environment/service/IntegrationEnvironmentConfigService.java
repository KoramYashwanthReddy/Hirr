package com.hyrrapp.modules.integration.environment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.*;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationEnvironmentConfigService {

    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationEnvironmentService environmentService;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationConfigValidationEngine validationEngine;
    private final IntegrationCredentialRepository credentialRepository;
    private final IntegrationConfigAuditService auditService;
    private final IntegrationOwnershipService ownershipService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<IntegrationEnvironmentConfigDto> listConfigs(UserPrincipal principal, Long environmentId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        List<IntegrationEnvironmentConfig> configs = configRepository.findByEnvironmentId(env.getId());
        return configs.stream().map(c -> toDto(c, env)).toList();
    }

    @Transactional(readOnly = true)
    public IntegrationEnvironmentConfigDto getConfigById(UserPrincipal principal, Long configId) {
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, config.getEnvironmentId());
        return toDto(config, env);
    }

    @Transactional(readOnly = true)
    public Optional<IntegrationEnvironmentConfigDto> getActiveConfig(UserPrincipal principal, Long environmentId, Long instanceId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = findAndAuthorizeInstance(principal, instanceId);

        return configRepository.findByEnvironmentIdAndInstanceIdAndIsActiveTrue(env.getId(), inst.getId())
                .map(c -> toDto(c, env));
    }

    @Transactional(readOnly = true)
    public Optional<IntegrationEnvironmentConfigDto> getLatestConfig(UserPrincipal principal, Long environmentId, Long instanceId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = findAndAuthorizeInstance(principal, instanceId);

        return configRepository.findLatestByEnvironmentIdAndInstanceId(env.getId(), inst.getId())
                .map(c -> toDto(c, env));
    }

    @Transactional
    public IntegrationEnvironmentConfigDto createDraftConfig(UserPrincipal principal, Long environmentId, CreateConfigRequest request) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = findAndAuthorizeInstance(principal, request.getInstanceId());

        Integer maxVersion = configRepository.findMaxVersion(env.getId(), inst.getId());
        int nextVersion = (maxVersion != null ? maxVersion : 0) + 1;

        String configJson = serializeConfigData(request.getConfigData());

        IntegrationEnvironmentConfig config = IntegrationEnvironmentConfig.builder()
                .environmentId(env.getId())
                .instanceId(inst.getId())
                .configStatus(ConfigLifecycleStatus.DRAFT)
                .validationStatus(ConfigValidationStatus.PENDING)
                .configVersion(nextVersion)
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
                "Created configuration version " + nextVersion + " for instance " + inst.getName(), "SUCCESS");

        return toDto(saved, env);
    }

    @Transactional
    public IntegrationEnvironmentConfigDto updateDraftConfig(UserPrincipal principal, Long environmentId, Long configId, UpdateConfigRequest request) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));

        if (!config.getEnvironmentId().equals(env.getId())) {
            throw new BadRequestException("Configuration does not belong to specified environment");
        }

        // Optimistic locking check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(config.getVersion())) {
            throw new BadRequestException("Concurrent modification detected. Configuration has been updated by another user.");
        }

        // Active configurations cannot be directly modified in-place; must clone or edit draft
        if (config.isActive() || ConfigLifecycleStatus.ACTIVE.equals(config.getConfigStatus())) {
            throw new BadRequestException("Active configuration cannot be modified in-place. Create a new draft revision instead.");
        }

        if (request.getConfigData() != null) {
            config.setConfigData(serializeConfigData(request.getConfigData()));
        }
        if (request.getCredentialReference() != null) {
            config.setCredentialReference(request.getCredentialReference());
        }

        config.setConfigStatus(ConfigLifecycleStatus.DRAFT);
        config.setValidationStatus(ConfigValidationStatus.PENDING);
        config.setUpdatedBy(principal.getEmail());
        config.setUpdatedAt(LocalDateTime.now());

        IntegrationEnvironmentConfig updated = configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_UPDATED,
                env.getId(), config.getInstanceId(), updated.getId(), null,
                "Updated draft configuration version " + updated.getConfigVersion(), "SUCCESS");

        return toDto(updated, env);
    }

    @Transactional
    public ConfigValidationResultDto validateConfig(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));
        IntegrationInstance inst = findAndAuthorizeInstance(principal, config.getInstanceId());

        config.setConfigStatus(ConfigLifecycleStatus.VALIDATING);
        configRepository.save(config);

        ConfigValidationResultDto result = validationEngine.validate(env, inst, config, principal.getEmail());

        config.setValidationStatus(result.getResult());
        config.setValidationSummary(result.getSummary());
        config.setLastValidatedAt(LocalDateTime.now());
        config.setConfigStatus(ConfigValidationStatus.VALID.equals(result.getResult()) || ConfigValidationStatus.WARNING.equals(result.getResult())
                ? ConfigLifecycleStatus.VALID
                : ConfigLifecycleStatus.DRAFT);
        configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_VALIDATED,
                env.getId(), inst.getId(), config.getId(), null,
                "Validation completed: " + result.getResult() + " - " + result.getSummary(), "SUCCESS");

        return result;
    }

    @Transactional(readOnly = true)
    public ConfigPreviewDiffDto previewChanges(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig proposed = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));
        IntegrationInstance inst = findAndAuthorizeInstance(principal, proposed.getInstanceId());

        Optional<IntegrationEnvironmentConfig> activeOpt = configRepository
                .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(env.getId(), inst.getId());

        Map<String, Object> activeMap = activeOpt.map(c -> sanitizeMap(parseConfigData(c.getConfigData()))).orElse(new HashMap<>());
        Map<String, Object> proposedMap = sanitizeMap(parseConfigData(proposed.getConfigData()));

        List<ConfigPreviewDiffDto.FieldDiffDto> differences = computeDiff(activeMap, proposedMap);

        return ConfigPreviewDiffDto.builder()
                .configId(proposed.getId())
                .instanceId(inst.getId())
                .instanceName(inst.getName())
                .environmentId(env.getId())
                .environmentKey(env.getEnvKey())
                .currentVersion(activeOpt.map(IntegrationEnvironmentConfig::getConfigVersion).orElse(null))
                .proposedVersion(proposed.getConfigVersion())
                .hasActiveConfig(activeOpt.isPresent())
                .differences(differences)
                .sanitizedActiveConfig(activeMap)
                .sanitizedProposedConfig(proposedMap)
                .build();
    }

    @Transactional
    public IntegrationEnvironmentConfigDto activateConfig(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));
        IntegrationInstance inst = findAndAuthorizeInstance(principal, config.getInstanceId());

        // Ensure validated
        if (ConfigValidationStatus.PENDING.equals(config.getValidationStatus())) {
            ConfigValidationResultDto valResult = validateConfig(principal, environmentId, configId);
            if (ConfigValidationStatus.INVALID.equals(valResult.getResult()) || ConfigValidationStatus.BLOCKED.equals(valResult.getResult())) {
                throw new BadRequestException("Cannot activate invalid configuration: " + valResult.getSummary());
            }
        } else if (ConfigValidationStatus.INVALID.equals(config.getValidationStatus()) || ConfigValidationStatus.BLOCKED.equals(config.getValidationStatus())) {
            throw new BadRequestException("Cannot activate configuration with validation status " + config.getValidationStatus());
        }

        // Atomically deactivate any currently active configuration for this environment and instance
        List<IntegrationEnvironmentConfig> currentActives = configRepository
                .findByEnvironmentId(env.getId()).stream()
                .filter(c -> c.getInstanceId().equals(inst.getId()) && c.isActive())
                .toList();

        for (IntegrationEnvironmentConfig oldActive : currentActives) {
            oldActive.setActive(false);
            oldActive.setConfigStatus(ConfigLifecycleStatus.DEACTIVATED);
            oldActive.setUpdatedBy(principal.getEmail());
            oldActive.setUpdatedAt(LocalDateTime.now());
            configRepository.save(oldActive);

            auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_DEACTIVATED,
                    env.getId(), inst.getId(), oldActive.getId(), null,
                    "Deactivated configuration version " + oldActive.getConfigVersion(), "SUCCESS");
        }

        // Activate target configuration
        config.setActive(true);
        config.setConfigStatus(ConfigLifecycleStatus.ACTIVE);
        config.setActivatedAt(LocalDateTime.now());
        config.setActivatedBy(principal.getEmail());
        config.setUpdatedBy(principal.getEmail());
        config.setUpdatedAt(LocalDateTime.now());

        IntegrationEnvironmentConfig activated = configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_ACTIVATED,
                env.getId(), inst.getId(), activated.getId(), null,
                "Activated configuration version " + activated.getConfigVersion() + " into " + env.getName(), "SUCCESS");

        return toDto(activated, env);
    }

    @Transactional
    public IntegrationEnvironmentConfigDto deactivateConfig(UserPrincipal principal, Long environmentId, Long configId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationEnvironmentConfig config = configRepository.findById(configId)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration not found: " + configId));

        if (!config.isActive()) {
            throw new BadRequestException("Configuration is not currently active");
        }

        config.setActive(false);
        config.setConfigStatus(ConfigLifecycleStatus.DEACTIVATED);
        config.setUpdatedBy(principal.getEmail());
        config.setUpdatedAt(LocalDateTime.now());

        IntegrationEnvironmentConfig deactivated = configRepository.save(config);

        auditService.recordAudit(principal, ConfigAuditOperationType.CONFIGURATION_DEACTIVATED,
                env.getId(), config.getInstanceId(), deactivated.getId(), null,
                "Manually deactivated configuration version " + deactivated.getConfigVersion(), "SUCCESS");

        return toDto(deactivated, env);
    }

    @Transactional
    public IntegrationEnvironmentConfigDto rollbackConfig(UserPrincipal principal, Long environmentId, Long instanceId, RollbackConfigRequest request) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = findAndAuthorizeInstance(principal, instanceId);

        IntegrationEnvironmentConfig targetOld = configRepository
                .findByEnvironmentIdAndInstanceIdAndConfigVersion(env.getId(), inst.getId(), request.getTargetVersion())
                .orElseThrow(() -> new ResourceNotFoundException("Target rollback version " + request.getTargetVersion() + " not found"));

        Integer maxVersion = configRepository.findMaxVersion(env.getId(), inst.getId());
        int nextVersion = (maxVersion != null ? maxVersion : 0) + 1;

        // Clone target old configuration into a new active version
        IntegrationEnvironmentConfig newConfig = IntegrationEnvironmentConfig.builder()
                .environmentId(env.getId())
                .instanceId(inst.getId())
                .configStatus(ConfigLifecycleStatus.ACTIVE)
                .validationStatus(ConfigValidationStatus.VALID)
                .configVersion(nextVersion)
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

        // Deactivate currently active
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
                "Rolled back to settings from version " + request.getTargetVersion() + ". New version: " + nextVersion, "SUCCESS");

        return toDto(saved, env);
    }

    @Transactional(readOnly = true)
    public List<IntegrationEnvironmentConfigDto> getConfigHistory(UserPrincipal principal, Long environmentId, Long instanceId) {
        IntegrationEnvironment env = environmentService.findAndAuthorize(principal, environmentId);
        IntegrationInstance inst = findAndAuthorizeInstance(principal, instanceId);

        return configRepository.findByEnvironmentIdAndInstanceIdOrderByConfigVersionDesc(env.getId(), inst.getId()).stream()
                .map(c -> toDto(c, env))
                .toList();
    }

    public List<ConfigPreviewDiffDto.FieldDiffDto> computeDiff(Map<String, Object> oldMap, Map<String, Object> newMap) {
        List<ConfigPreviewDiffDto.FieldDiffDto> diffs = new ArrayList<>();
        Set<String> allKeys = new TreeSet<>();
        if (oldMap != null) allKeys.addAll(oldMap.keySet());
        if (newMap != null) allKeys.addAll(newMap.keySet());

        for (String key : allKeys) {
            Object oldVal = oldMap != null ? oldMap.get(key) : null;
            Object newVal = newMap != null ? newMap.get(key) : null;

            if (oldVal == null && newVal != null) {
                diffs.add(new ConfigPreviewDiffDto.FieldDiffDto(key, null, newVal, "ADDED"));
            } else if (oldVal != null && newVal == null) {
                diffs.add(new ConfigPreviewDiffDto.FieldDiffDto(key, oldVal, null, "REMOVED"));
            } else if (!Objects.equals(oldVal, newVal)) {
                diffs.add(new ConfigPreviewDiffDto.FieldDiffDto(key, oldVal, newVal, "MODIFIED"));
            } else {
                diffs.add(new ConfigPreviewDiffDto.FieldDiffDto(key, oldVal, newVal, "UNCHANGED"));
            }
        }
        return diffs;
    }

    private IntegrationInstance findAndAuthorizeInstance(UserPrincipal principal, Long instanceId) {
        IntegrationInstance inst = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));
        ownershipService.verifyAccess(principal, inst, com.hyrrapp.modules.integration.model.IntegrationCapability.CONFIGURE_INTEGRATION);
        return inst;
    }

    private String serializeConfigData(Map<String, Object> data) {
        if (data == null || data.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception ex) {
            throw new BadRequestException("Invalid JSON configuration data: " + ex.getMessage());
        }
    }

    private Map<String, Object> parseConfigData(String json) {
        if (json == null || json.isBlank()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            return new HashMap<>();
        }
    }

    public Map<String, Object> sanitizeMap(Map<String, Object> map) {
        if (map == null) return new HashMap<>();
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String k = entry.getKey().toLowerCase();
            if (k.contains("secret") || k.contains("password") || k.contains("token") || k.contains("api_key") || k.contains("private_key")) {
                sanitized.put(entry.getKey(), "***REDACTED***");
            } else {
                sanitized.put(entry.getKey(), entry.getValue());
            }
        }
        return sanitized;
    }

    public IntegrationEnvironmentConfigDto toDto(IntegrationEnvironmentConfig config, IntegrationEnvironment env) {
        IntegrationInstance inst = instanceRepository.findById(config.getInstanceId()).orElse(null);
        Map<String, Object> parsed = sanitizeMap(parseConfigData(config.getConfigData()));
        boolean hasVaultCred = credentialRepository.findByInstanceId(config.getInstanceId()).isPresent();

        return IntegrationEnvironmentConfigDto.builder()
                .id(config.getId())
                .environmentId(config.getEnvironmentId())
                .environmentKey(env != null ? env.getEnvKey() : null)
                .environmentName(env != null ? env.getName() : null)
                .instanceId(config.getInstanceId())
                .instanceName(inst != null ? inst.getName() : "Unknown Instance")
                .providerId(inst != null ? inst.getProviderId() : "unknown")
                .configStatus(config.getConfigStatus())
                .validationStatus(config.getValidationStatus())
                .configVersion(config.getConfigVersion())
                .configData(parsed)
                .credentialReference(config.getCredentialReference())
                .hasCredentialConfigured(hasVaultCred || (config.getCredentialReference() != null && !config.getCredentialReference().isBlank()))
                .lastValidatedAt(config.getLastValidatedAt())
                .validationSummary(config.getValidationSummary())
                .active(config.isActive())
                .activatedAt(config.getActivatedAt())
                .activatedBy(config.getActivatedBy())
                .version(config.getVersion())
                .createdBy(config.getCreatedBy())
                .updatedBy(config.getUpdatedBy())
                .createdAt(config.getCreatedAt())
                .updatedAt(config.getUpdatedAt())
                .parentConfigId(config.getParentConfigId())
                .changeSummary(config.getChangeSummary())
                .changeClassification(config.getChangeClassification())
                .riskLevel(config.getRiskLevel())
                .approvalStatus(config.getApprovalStatus())
                .configChecksum(config.getConfigChecksum())
                .compatibilityStatus(config.getCompatibilityStatus())
                .build();
    }
}
