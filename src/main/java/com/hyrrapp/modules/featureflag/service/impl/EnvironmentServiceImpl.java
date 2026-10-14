package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.Environment;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagEnvironmentConfig;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.EnvironmentService;
import com.hyrrapp.modules.featureflag.service.RuntimeEnvironmentResolver;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnvironmentServiceImpl implements EnvironmentService {

    private final EnvironmentRepository environmentRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final FeatureFlagEnvironmentConfigRepository configRepository;
    private final RuntimeEnvironmentResolver runtimeEnvironmentResolver;
    private final SuperAdminAuditLogService auditLogService;

    @Autowired(required = false)
    private FeatureAuditService featureAuditService;

    @PostConstruct
    public void init() {
        try {
            seedDefaultEnvironmentsIfEmpty();
        } catch (Exception e) {
            log.warn("Could not seed default environments: {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public EnvironmentResponse createEnvironment(CreateEnvironmentRequest request, Long actorId, String actorEmail) {
        String normalizedKey = request.getKey().trim().toLowerCase();

        if (environmentRepository.existsByKey(normalizedKey)) {
            throw new DuplicateResourceException("Environment", "key", normalizedKey);
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";
        boolean isDefault = Boolean.TRUE.equals(request.getIsDefault());

        if (isDefault) {
            // Demote any existing default
            environmentRepository.findByIsDefaultTrue().ifPresent(existingDefault -> {
                existingDefault.setDefault(false);
                environmentRepository.save(existingDefault);
            });
        }

        Environment env = Environment.builder()
                .name(request.getName().trim())
                .key(normalizedKey)
                .description(request.getDescription())
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(isDefault)
                .createdBy(actor)
                .updatedBy(actor)
                .build();

        Environment saved = environmentRepository.save(env);

        // Safe Defaults: Initialize configurations for all existing flags as DISABLED (enabled=false)
        List<FeatureFlag> flags = featureFlagRepository.findAll();
        for (FeatureFlag flag : flags) {
            FeatureFlagEnvironmentConfig config = FeatureFlagEnvironmentConfig.builder()
                    .featureFlag(flag)
                    .environment(saved)
                    .enabled(false) // Safe default: never silently enable
                    .createdBy(actor)
                    .updatedBy(actor)
                    .build();
            configRepository.save(config);
        }

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                saved.getKey(),
                "ENVIRONMENT_CREATED",
                String.format("Created environment '%s' [%s] with %d flags initialized to disabled",
                        saved.getName(), saved.getKey(), flags.size())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "ENVIRONMENT_CREATED",
                    AuditResourceType.ENVIRONMENT,
                    saved.getId().toString(),
                    null,
                    saved.getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ENV_CREATE",
                    String.format("Created environment '%s' [%s]", saved.getName(), saved.getKey()),
                    null,
                    saved
            );
        }

        log.info("Environment created: {} [{}] by {}", saved.getName(), saved.getKey(), actor);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EnvironmentResponse> getEnvironments(EnvironmentStatus status, String search, Pageable pageable) {
        Page<Environment> page = environmentRepository.searchEnvironments(status, search, pageable);
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnvironmentResponse> getAllActiveEnvironments() {
        return environmentRepository.findAllByStatusOrderByCreatedAtAsc(EnvironmentStatus.ACTIVE)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public EnvironmentResponse getEnvironmentById(Long id) {
        Environment env = environmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", id));
        return mapToResponse(env);
    }

    @Override
    @Transactional(readOnly = true)
    public EnvironmentResponse getEnvironmentByKey(String key) {
        String normalized = key.trim().toLowerCase();
        Environment env = environmentRepository.findByKey(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "key", normalized));
        return mapToResponse(env);
    }

    @Override
    @Transactional
    public EnvironmentResponse updateEnvironment(Long id, UpdateEnvironmentRequest request, Long actorId, String actorEmail) {
        Environment env = environmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", id));

        if (env.getStatus() == EnvironmentStatus.ARCHIVED) {
            throw new BadRequestException("Cannot edit an archived environment.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";
        Map<String, Object> beforeState = Map.of(
                "name", env.getName(),
                "description", env.getDescription() != null ? env.getDescription() : "",
                "isDefault", env.isDefault()
        );

        env.setName(request.getName().trim());
        env.setDescription(request.getDescription());
        env.setUpdatedBy(actor);

        if (Boolean.TRUE.equals(request.getIsDefault()) && !env.isDefault()) {
            environmentRepository.findByIsDefaultTrue().ifPresent(existingDefault -> {
                existingDefault.setDefault(false);
                environmentRepository.save(existingDefault);
            });
            env.setDefault(true);
        }

        Environment updated = environmentRepository.save(env);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getKey(),
                "ENVIRONMENT_UPDATED",
                String.format("Updated environment '%s' [%s]", updated.getName(), updated.getKey())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "ENVIRONMENT_UPDATED",
                    AuditResourceType.ENVIRONMENT,
                    updated.getId().toString(),
                    null,
                    updated.getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "ENV_UPDATE",
                    String.format("Updated environment '%s' [%s]", updated.getName(), updated.getKey()),
                    beforeState,
                    updated
            );
        }

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public EnvironmentResponse updateEnvironmentStatus(Long id, EnvironmentStatus newStatus, Long actorId, String actorEmail) {
        Environment env = environmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", id));

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        if (newStatus == EnvironmentStatus.ARCHIVED) {
            return archiveEnvironment(id, actorId, actorEmail);
        }

        // Cannot deactivate default environment or active runtime environment
        if (newStatus == EnvironmentStatus.INACTIVE) {
            if (env.isDefault()) {
                throw new BadRequestException("Cannot deactivate the default environment.");
            }
            if (env.getKey().equalsIgnoreCase(runtimeEnvironmentResolver.getRuntimeEnvironmentKey())) {
                throw new BadRequestException("Cannot deactivate the active runtime environment (" + env.getKey() + ").");
            }
        }

        EnvironmentStatus oldStatus = env.getStatus();
        env.setStatus(newStatus);
        env.setUpdatedBy(actor);
        Environment updated = environmentRepository.save(env);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getKey(),
                "ENVIRONMENT_STATUS_CHANGED",
                String.format("Changed status of environment '%s' from %s to %s", updated.getKey(), oldStatus, newStatus)
        );

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public EnvironmentResponse archiveEnvironment(Long id, Long actorId, String actorEmail) {
        Environment env = environmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", id));

        if (env.isDefault()) {
            throw new BadRequestException("Cannot archive the default environment.");
        }

        if (env.getKey().equalsIgnoreCase(runtimeEnvironmentResolver.getRuntimeEnvironmentKey())) {
            throw new BadRequestException("Cannot archive the active runtime environment (" + env.getKey() + ").");
        }

        if (env.getStatus() == EnvironmentStatus.ARCHIVED) {
            return mapToResponse(env);
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";
        env.setStatus(EnvironmentStatus.ARCHIVED);
        env.setArchivedAt(LocalDateTime.now());
        env.setUpdatedBy(actor);

        Environment saved = environmentRepository.save(env);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                saved.getKey(),
                "ENVIRONMENT_ARCHIVED",
                String.format("Archived environment '%s'", saved.getKey())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EnvironmentStatsResponse getStats() {
        long total = environmentRepository.count();
        long active = environmentRepository.countByStatus(EnvironmentStatus.ACTIVE);
        long inactive = environmentRepository.countByStatus(EnvironmentStatus.INACTIVE);
        long archived = environmentRepository.countByStatus(EnvironmentStatus.ARCHIVED);

        String defaultKey = environmentRepository.findByIsDefaultTrue()
                .map(Environment::getKey)
                .orElse("production");

        return EnvironmentStatsResponse.builder()
                .totalEnvironments(total)
                .activeEnvironments(active)
                .inactiveEnvironments(inactive)
                .archivedEnvironments(archived)
                .defaultEnvironmentKey(defaultKey)
                .runtimeEnvironmentKey(runtimeEnvironmentResolver.getRuntimeEnvironmentKey())
                .build();
    }

    @Override
    @Transactional
    public Page<FeatureEnvironmentConfigResponse> getFeatureConfigsForEnvironment(Long environmentId, String search, Pageable pageable) {
        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", environmentId));

        // Ensure all flags have a config row for this environment (lazy self-healing)
        ensureConfigurationsExistForEnvironment(env);

        Page<FeatureFlagEnvironmentConfig> page = configRepository.searchByEnvironment(environmentId, search, pageable);
        return page.map(this::mapToConfigResponse);
    }

    @Override
    @Transactional
    public FeatureEnvironmentConfigResponse getFeatureConfigForEnvironment(Long environmentId, Long featureId) {
        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", environmentId));

        FeatureFlag flag = featureFlagRepository.findById(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", featureId));

        FeatureFlagEnvironmentConfig config = configRepository
                .findByFeatureFlagIdAndEnvironmentId(featureId, environmentId)
                .orElseGet(() -> configRepository.save(FeatureFlagEnvironmentConfig.builder()
                        .featureFlag(flag)
                        .environment(env)
                        .enabled(false) // Safe default
                        .createdBy("System")
                        .updatedBy("System")
                        .build()));

        return mapToConfigResponse(config);
    }

    @Override
    @Transactional
    public FeatureEnvironmentConfigResponse updateFeatureEnvironmentConfig(
            Long environmentId,
            Long featureId,
            UpdateFeatureEnvironmentConfigRequest request,
            Long actorId,
            String actorEmail
    ) {
        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", environmentId));

        if (env.getStatus() == EnvironmentStatus.ARCHIVED) {
            throw new BadRequestException("Cannot modify configurations for an archived environment.");
        }

        FeatureFlag flag = featureFlagRepository.findById(featureId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", featureId));

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        FeatureFlagEnvironmentConfig config = configRepository
                .findByFeatureFlagIdAndEnvironmentId(featureId, environmentId)
                .orElseGet(() -> FeatureFlagEnvironmentConfig.builder()
                        .featureFlag(flag)
                        .environment(env)
                        .enabled(false)
                        .createdBy(actor)
                        .updatedBy(actor)
                        .build());

        boolean oldEnabled = config.isEnabled();
        boolean newEnabled = Boolean.TRUE.equals(request.getEnabled());
        config.setEnabled(newEnabled);
        config.setUpdatedBy(actor);

        FeatureFlagEnvironmentConfig saved = configRepository.save(config);

        auditLogService.logAction(
                actorId,
                actor,
                flag.getId(),
                flag.getFlagKey(),
                "FEATURE_ENV_CONFIG_UPDATED",
                String.format("Updated flag '%s' in environment '%s' from enabled=%s to enabled=%s",
                        flag.getFlagKey(), env.getKey(), oldEnabled, newEnabled)
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "ENVIRONMENT_CONFIG_CHANGED",
                    AuditResourceType.ENVIRONMENT,
                    saved.getId().toString(),
                    flag.getFlagKey(),
                    env.getKey(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "FLAG_ENV_TOGGLE",
                    String.format("Updated flag '%s' in environment '%s' from enabled=%s to enabled=%s",
                            flag.getFlagKey(), env.getKey(), oldEnabled, newEnabled),
                    Map.of("enabled", oldEnabled),
                    Map.of("enabled", newEnabled)
            );
        }

        log.info("Feature '{}' in env '{}' toggled to {} by {}", flag.getFlagKey(), env.getKey(), newEnabled, actor);
        return mapToConfigResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFeatureEnabledInRuntime(String flagKey) {
        String runtimeKey = runtimeEnvironmentResolver.getRuntimeEnvironmentKey();
        return isFeatureEnabled(flagKey, runtimeKey);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isFeatureEnabled(String flagKey, String environmentKey) {
        if (flagKey == null || environmentKey == null) {
            return false;
        }

        String normalizedFlag = flagKey.trim().toUpperCase();
        String normalizedEnv = environmentKey.trim().toLowerCase();

        // 1. Verify flag exists and is not archived
        Optional<FeatureFlag> flagOpt = featureFlagRepository.findByFlagKey(normalizedFlag);
        if (flagOpt.isEmpty()) {
            return false;
        }
        FeatureFlag flag = flagOpt.get();
        if (flag.getStatus() != null && flag.getStatus().name().equals("ARCHIVED")) {
            return false;
        }

        // 2. Verify environment exists and is ACTIVE
        Optional<Environment> envOpt = environmentRepository.findByKey(normalizedEnv);
        if (envOpt.isEmpty() || envOpt.get().getStatus() != EnvironmentStatus.ACTIVE) {
            return false;
        }

        // 3. Check environment-specific config
        return configRepository.findByFeatureFlagFlagKeyAndEnvironmentKey(normalizedFlag, normalizedEnv)
                .map(FeatureFlagEnvironmentConfig::isEnabled)
                .orElse(false); // Safe default: disabled
    }

    @Override
    @Transactional
    public void seedDefaultEnvironmentsIfEmpty() {
        if (environmentRepository.count() > 0) {
            return;
        }

        log.info("Seeding foundational environments (Development, Staging, Production)...");

        Environment dev = Environment.builder()
                .name("Development")
                .key("development")
                .description("Development and local engineering test environment")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(false)
                .createdBy("System Seeder")
                .updatedBy("System Seeder")
                .build();

        Environment staging = Environment.builder()
                .name("Staging")
                .key("staging")
                .description("Staging and pre-production QA environment")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(false)
                .createdBy("System Seeder")
                .updatedBy("System Seeder")
                .build();

        Environment prod = Environment.builder()
                .name("Production")
                .key("production")
                .description("Production live customer environment")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(true)
                .createdBy("System Seeder")
                .updatedBy("System Seeder")
                .build();

        List<Environment> savedEnvs = environmentRepository.saveAll(List.of(dev, staging, prod));

        // Connect existing feature flags with foundational environments
        List<FeatureFlag> flags = featureFlagRepository.findAll();
        for (Environment env : savedEnvs) {
            for (FeatureFlag flag : flags) {
                // In Production: inherit default flag.isEnabled(); in Dev/Staging: inherit flag.isEnabled() as reasonable default
                boolean enabled = "production".equals(env.getKey()) ? flag.isEnabled() : flag.isEnabled();
                FeatureFlagEnvironmentConfig cfg = FeatureFlagEnvironmentConfig.builder()
                        .featureFlag(flag)
                        .environment(env)
                        .enabled(enabled)
                        .createdBy("System Seeder")
                        .updatedBy("System Seeder")
                        .build();
                configRepository.save(cfg);
            }
        }

        log.info("Successfully seeded 3 foundational environments with {} flag configurations.", flags.size() * 3);
    }

    private void ensureConfigurationsExistForEnvironment(Environment env) {
        List<FeatureFlag> flags = featureFlagRepository.findAll();
        for (FeatureFlag flag : flags) {
            if (configRepository.findByFeatureFlagIdAndEnvironmentId(flag.getId(), env.getId()).isEmpty()) {
                FeatureFlagEnvironmentConfig cfg = FeatureFlagEnvironmentConfig.builder()
                        .featureFlag(flag)
                        .environment(env)
                        .enabled(false) // safe default
                        .createdBy("System")
                        .updatedBy("System")
                        .build();
                configRepository.save(cfg);
            }
        }
    }

    private EnvironmentResponse mapToResponse(Environment env) {
        long totalFlags = configRepository.countByEnvironmentId(env.getId());
        long enabledFlags = configRepository.countByEnvironmentIdAndEnabledTrue(env.getId());

        return EnvironmentResponse.builder()
                .id(env.getId())
                .name(env.getName())
                .key(env.getKey())
                .description(env.getDescription())
                .status(env.getStatus())
                .isDefault(env.isDefault())
                .version(env.getVersion())
                .totalFlagsCount(totalFlags)
                .enabledFlagsCount(enabledFlags)
                .createdBy(env.getCreatedBy())
                .updatedBy(env.getUpdatedBy())
                .createdAt(env.getCreatedAt())
                .updatedAt(env.getUpdatedAt())
                .archivedAt(env.getArchivedAt())
                .build();
    }

    private FeatureEnvironmentConfigResponse mapToConfigResponse(FeatureFlagEnvironmentConfig cfg) {
        return FeatureEnvironmentConfigResponse.builder()
                .id(cfg.getId())
                .featureFlagId(cfg.getFeatureFlag().getId())
                .featureFlagName(cfg.getFeatureFlag().getName())
                .featureFlagKey(cfg.getFeatureFlag().getFlagKey())
                .featureFlagCategory(cfg.getFeatureFlag().getCategory())
                .featureFlagStatus(cfg.getFeatureFlag().getStatus())
                .environmentId(cfg.getEnvironment().getId())
                .environmentKey(cfg.getEnvironment().getKey())
                .environmentName(cfg.getEnvironment().getName())
                .enabled(cfg.isEnabled())
                .version(cfg.getVersion())
                .updatedBy(cfg.getUpdatedBy())
                .updatedAt(cfg.getUpdatedAt())
                .build();
    }
}
