package com.hyrrapp.modules.integration.environment.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.CreateEnvironmentRequest;
import com.hyrrapp.modules.integration.environment.dto.IntegrationEnvironmentDto;
import com.hyrrapp.modules.integration.environment.dto.UpdateEnvironmentRequest;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.environment.model.EnvironmentType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentRepository;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationEnvironmentService {

    private final IntegrationEnvironmentRepository environmentRepository;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationConfigAuditService auditService;
    private final IntegrationAuthorizationService authorizationService;

    @Transactional
    public List<IntegrationEnvironmentDto> listEnvironments(UserPrincipal principal) {
        verifyPrincipal(principal);
        ensureDefaultEnvironments(principal);

        Long companyId = authorizationService.resolvePrimaryCompanyId(principal);
        List<IntegrationEnvironment> envs;
        if (companyId != null) {
            envs = environmentRepository.findByScopeAndCompanyIdAndStatusNotOrderByOrderIndexAsc(
                    IntegrationScope.COMPANY, companyId, EnvironmentLifecycleStatus.ARCHIVED);
        } else if (isPlatformAdmin(principal)) {
            envs = environmentRepository.findByScopeAndStatusNotOrderByOrderIndexAsc(
                    IntegrationScope.PLATFORM, EnvironmentLifecycleStatus.ARCHIVED);
        } else {
            envs = environmentRepository.findByScopeAndUserIdAndStatusNotOrderByOrderIndexAsc(
                    IntegrationScope.PERSONAL_USER, principal.getId(), EnvironmentLifecycleStatus.ARCHIVED);
        }

        return envs.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public IntegrationEnvironmentDto getEnvironmentById(UserPrincipal principal, Long environmentId) {
        IntegrationEnvironment env = findAndAuthorize(principal, environmentId);
        return toDto(env);
    }

    @Transactional
    public IntegrationEnvironmentDto createEnvironment(UserPrincipal principal, CreateEnvironmentRequest request) {
        verifyPrincipal(principal);

        String envKey = request.getEnvKey().trim().toLowerCase();
        IntegrationScope scope = determineScope(principal, request.getScope());
        Long companyId = IntegrationScope.COMPANY.equals(scope) ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        Long userId = IntegrationScope.PERSONAL_USER.equals(scope) ? principal.getId() : null;

        // Check for duplicate envKey in tenant scope
        boolean exists = checkDuplicateKey(scope, companyId, userId, envKey);
        if (exists) {
            throw new DuplicateResourceException("Environment with key '" + envKey + "' already exists in this scope");
        }

        EnvironmentType type = request.getEnvironmentType() != null ? request.getEnvironmentType() : EnvironmentType.CUSTOM;
        boolean isProd = Boolean.TRUE.equals(request.getIsProduction()) || EnvironmentType.PRODUCTION.equals(type);

        IntegrationEnvironment env = IntegrationEnvironment.builder()
                .envKey(envKey)
                .name(request.getName().trim())
                .environmentType(type)
                .description(request.getDescription())
                .status(EnvironmentLifecycleStatus.ACTIVE)
                .scope(scope)
                .companyId(companyId)
                .userId(userId)
                .orderIndex(request.getOrderIndex() != null ? request.getOrderIndex() : 50)
                .isProduction(isProd)
                .createdBy(principal.getEmail())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        IntegrationEnvironment saved = environmentRepository.save(env);

        auditService.recordAudit(principal, ConfigAuditOperationType.ENVIRONMENT_CREATED,
                saved.getId(), null, null, null,
                "Created environment " + saved.getName() + " (" + saved.getEnvKey() + ")", "SUCCESS");

        return toDto(saved);
    }

    @Transactional
    public IntegrationEnvironmentDto updateEnvironment(UserPrincipal principal, Long environmentId, UpdateEnvironmentRequest request) {
        IntegrationEnvironment env = findAndAuthorize(principal, environmentId);

        if (request.getName() != null && !request.getName().isBlank()) {
            env.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            env.setDescription(request.getDescription());
        }
        if (request.getEnvironmentType() != null) {
            env.setEnvironmentType(request.getEnvironmentType());
            if (EnvironmentType.PRODUCTION.equals(request.getEnvironmentType())) {
                env.setProduction(true);
            }
        }
        if (request.getIsProduction() != null) {
            env.setProduction(request.getIsProduction());
        }
        if (request.getStatus() != null) {
            env.setStatus(request.getStatus());
        }
        if (request.getOrderIndex() != null) {
            env.setOrderIndex(request.getOrderIndex());
        }

        env.setUpdatedBy(principal.getEmail());
        env.setUpdatedAt(LocalDateTime.now());
        IntegrationEnvironment updated = environmentRepository.save(env);

        auditService.recordAudit(principal, ConfigAuditOperationType.ENVIRONMENT_UPDATED,
                updated.getId(), null, null, null,
                "Updated metadata for environment " + updated.getName(), "SUCCESS");

        return toDto(updated);
    }

    @Transactional
    public void archiveEnvironment(UserPrincipal principal, Long environmentId) {
        IntegrationEnvironment env = findAndAuthorize(principal, environmentId);

        if (env.isProduction()) {
            throw new BadRequestException("Production environment cannot be archived directly");
        }

        env.setStatus(EnvironmentLifecycleStatus.ARCHIVED);
        env.setArchivedAt(LocalDateTime.now());
        env.setUpdatedBy(principal.getEmail());
        env.setUpdatedAt(LocalDateTime.now());
        environmentRepository.save(env);

        auditService.recordAudit(principal, ConfigAuditOperationType.ENVIRONMENT_ARCHIVED,
                env.getId(), null, null, null,
                "Archived environment " + env.getName(), "SUCCESS");
    }

    public IntegrationEnvironment findAndAuthorize(UserPrincipal principal, Long environmentId) {
        verifyPrincipal(principal);
        IntegrationEnvironment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration environment not found: " + environmentId));

        if (EnvironmentLifecycleStatus.ARCHIVED.equals(env.getStatus())) {
            throw new ResourceNotFoundException("Integration environment is archived: " + environmentId);
        }

        if (isPlatformAdmin(principal)) {
            return env;
        }

        Long primaryCompanyId = authorizationService.resolvePrimaryCompanyId(principal);
        if (IntegrationScope.COMPANY.equals(env.getScope())) {
            if (primaryCompanyId == null || !primaryCompanyId.equals(env.getCompanyId())) {
                throw new AccessDeniedException("Access denied to environment: cross-tenant boundary");
            }
        } else if (IntegrationScope.PERSONAL_USER.equals(env.getScope())) {
            if (!principal.getId().equals(env.getUserId())) {
                throw new AccessDeniedException("Access denied to environment: cross-user boundary");
            }
        }

        return env;
    }

    private void ensureDefaultEnvironments(UserPrincipal principal) {
        IntegrationScope scope = determineScope(principal, null);
        Long companyId = IntegrationScope.COMPANY.equals(scope) ? authorizationService.resolvePrimaryCompanyId(principal) : null;
        Long userId = IntegrationScope.PERSONAL_USER.equals(scope) ? principal.getId() : null;

        long count = environmentRepository.countActiveEnvironments(scope, companyId, userId);
        if (count > 0) {
            return;
        }

        log.info("Seeding standard default integration environments for scope={}, companyId={}, userId={}", scope, companyId, userId);

        List<IntegrationEnvironment> defaults = List.of(
                IntegrationEnvironment.builder()
                        .envKey("development")
                        .name("Development")
                        .environmentType(EnvironmentType.DEVELOPMENT)
                        .description("Local development and developer sandbox integrations")
                        .status(EnvironmentLifecycleStatus.ACTIVE)
                        .scope(scope)
                        .companyId(companyId)
                        .userId(userId)
                        .orderIndex(10)
                        .isProduction(false)
                        .createdBy("SYSTEM")
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build(),
                IntegrationEnvironment.builder()
                        .envKey("testing")
                        .name("Testing / QA")
                        .environmentType(EnvironmentType.TESTING)
                        .description("Automated test suites, end-to-end integration tests, and QA verification")
                        .status(EnvironmentLifecycleStatus.ACTIVE)
                        .scope(scope)
                        .companyId(companyId)
                        .userId(userId)
                        .orderIndex(20)
                        .isProduction(false)
                        .createdBy("SYSTEM")
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build(),
                IntegrationEnvironment.builder()
                        .envKey("staging")
                        .name("Staging")
                        .environmentType(EnvironmentType.STAGING)
                        .description("Pre-production mirror environment for regression testing and deployment verification")
                        .status(EnvironmentLifecycleStatus.ACTIVE)
                        .scope(scope)
                        .companyId(companyId)
                        .userId(userId)
                        .orderIndex(30)
                        .isProduction(false)
                        .createdBy("SYSTEM")
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build(),
                IntegrationEnvironment.builder()
                        .envKey("production")
                        .name("Production")
                        .environmentType(EnvironmentType.PRODUCTION)
                        .description("Live operational integration environment with production credentials and high availability")
                        .status(EnvironmentLifecycleStatus.ACTIVE)
                        .scope(scope)
                        .companyId(companyId)
                        .userId(userId)
                        .orderIndex(40)
                        .isProduction(true)
                        .createdBy("SYSTEM")
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build()
        );

        environmentRepository.saveAll(defaults);
    }

    private boolean checkDuplicateKey(IntegrationScope scope, Long companyId, Long userId, String envKey) {
        if (IntegrationScope.COMPANY.equals(scope)) {
            return environmentRepository.findByScopeAndCompanyIdAndEnvKey(scope, companyId, envKey).isPresent();
        } else if (IntegrationScope.PERSONAL_USER.equals(scope)) {
            return environmentRepository.findByScopeAndUserIdAndEnvKey(scope, userId, envKey).isPresent();
        } else {
            return environmentRepository.findByScopeAndEnvKey(scope, envKey).isPresent();
        }
    }

    private IntegrationScope determineScope(UserPrincipal principal, IntegrationScope requested) {
        if (requested != null && isPlatformAdmin(principal)) {
            return requested;
        }
        Long companyId = authorizationService.resolvePrimaryCompanyId(principal);
        if (companyId != null) {
            return IntegrationScope.COMPANY;
        }
        if (isPlatformAdmin(principal)) {
            return IntegrationScope.PLATFORM;
        }
        return IntegrationScope.PERSONAL_USER;
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal != null && principal.getRole() != null &&
                "SUPER_ADMIN".equalsIgnoreCase(principal.getRole().name());
    }

    private void verifyPrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("User must be authenticated");
        }
    }

    public IntegrationEnvironmentDto toDto(IntegrationEnvironment env) {
        int activeConfigs = configRepository.findByEnvironmentIdAndIsActiveTrue(env.getId()).size();
        return IntegrationEnvironmentDto.builder()
                .id(env.getId())
                .envKey(env.getEnvKey())
                .name(env.getName())
                .environmentType(env.getEnvironmentType())
                .description(env.getDescription())
                .status(env.getStatus())
                .scope(env.getScope())
                .companyId(env.getCompanyId())
                .userId(env.getUserId())
                .orderIndex(env.getOrderIndex())
                .isProduction(env.isProduction())
                .version(env.getVersion())
                .activeConfigCount(activeConfigs)
                .createdAt(env.getCreatedAt())
                .updatedAt(env.getUpdatedAt())
                .build();
    }
}
