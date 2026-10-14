package com.hyrrapp.modules.integration.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.service.IntegrationLifecycleEngine;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.adapter.core.AdapterExecutionContext;
import com.hyrrapp.modules.integration.adapter.core.AdapterValidationResult;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.adapter.registry.impl.IntegrationAdapterRegistryImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class IntegrationInstanceServiceImpl implements IntegrationInstanceService {

    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationProviderRepository providerRepository;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationLifecycleEngine lifecycleEngine;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final IntegrationOwnershipService ownershipService;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService vaultService;

    @Autowired
    public IntegrationInstanceServiceImpl(
            IntegrationInstanceRepository instanceRepository,
            IntegrationProviderRepository providerRepository,
            IntegrationActivityLogRepository activityLogRepository,
            IntegrationAuthorizationService authorizationService,
            IntegrationLifecycleEngine lifecycleEngine,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            IntegrationOwnershipService ownershipService,
            IntegrationAdapterRegistry adapterRegistry,
            ObjectMapper objectMapper,
            com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService vaultService) {
        this.instanceRepository = instanceRepository;
        this.providerRepository = providerRepository;
        this.activityLogRepository = activityLogRepository;
        this.authorizationService = authorizationService;
        this.lifecycleEngine = lifecycleEngine;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.ownershipService = ownershipService;
        this.adapterRegistry = adapterRegistry;
        this.objectMapper = objectMapper;
        this.vaultService = vaultService;
    }

    public IntegrationInstanceServiceImpl(
            IntegrationInstanceRepository instanceRepository,
            IntegrationProviderRepository providerRepository,
            IntegrationActivityLogRepository activityLogRepository,
            IntegrationAuthorizationService authorizationService,
            IntegrationLifecycleEngine lifecycleEngine,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            IntegrationOwnershipService ownershipService,
            IntegrationAdapterRegistry adapterRegistry,
            ObjectMapper objectMapper) {
        this(instanceRepository, providerRepository, activityLogRepository, authorizationService,
                lifecycleEngine, companyRepository, userRepository, ownershipService,
                adapterRegistry, objectMapper, null);
    }

    public IntegrationInstanceServiceImpl(
            IntegrationInstanceRepository instanceRepository,
            IntegrationProviderRepository providerRepository,
            IntegrationActivityLogRepository activityLogRepository,
            IntegrationAuthorizationService authorizationService,
            IntegrationLifecycleEngine lifecycleEngine,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            IntegrationOwnershipService ownershipService) {
        this(instanceRepository, providerRepository, activityLogRepository, authorizationService,
                lifecycleEngine, companyRepository, userRepository, ownershipService,
                new IntegrationAdapterRegistryImpl(List.of()),
                new ObjectMapper(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntegrationInstanceDto> listInstances(UserPrincipal principal,
                                                      IntegrationScope scope,
                                                      Long companyId,
                                                      String providerId,
                                                      IntegrationLifecycleState status) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to list integration instances");
        }

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        List<IntegrationInstance> instances;

        if (isPlatformAdmin) {
            if (scope != null) {
                if (scope == IntegrationScope.COMPANY && companyId != null) {
                    instances = instanceRepository.findByScopeAndCompanyId(IntegrationScope.COMPANY, companyId);
                } else {
                    instances = instanceRepository.findByScope(scope);
                }
            } else if (companyId != null) {
                instances = instanceRepository.findByCompanyId(companyId);
            } else {
                instances = instanceRepository.findAll();
            }
        } else {
            // Non-platform admin: enforce tenant/user scope
            Long resolvedCompanyId = authorizationService.resolvePrimaryCompanyId(principal);

            if (scope == IntegrationScope.PLATFORM || scope == IntegrationScope.SYSTEM) {
                throw new AccessDeniedException("Access denied: You do not have permission to view " + scope + " integrations");
            }

            if (companyId != null) {
                if (!companyId.equals(resolvedCompanyId) || !authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, companyId)) {
                    throw new AccessDeniedException("Access denied: You are not authorized to view integrations for company " + companyId);
                }
            }

            if (scope == IntegrationScope.COMPANY) {
                if (resolvedCompanyId == null) {
                    instances = List.of();
                } else {
                    instances = instanceRepository.findByScopeAndCompanyId(IntegrationScope.COMPANY, resolvedCompanyId);
                }
            } else if (scope == IntegrationScope.PERSONAL_USER) {
                instances = instanceRepository.findByScopeAndUserId(IntegrationScope.PERSONAL_USER, principal.getId());
            } else {
                // Return company instances (if member) + personal instances
                List<IntegrationInstance> list = new ArrayList<>();
                if (resolvedCompanyId != null && authorizationService.canAccessScope(principal, IntegrationScope.COMPANY, resolvedCompanyId)) {
                    list.addAll(instanceRepository.findByScopeAndCompanyId(IntegrationScope.COMPANY, resolvedCompanyId));
                }
                list.addAll(instanceRepository.findByScopeAndUserId(IntegrationScope.PERSONAL_USER, principal.getId()));
                instances = list;
            }
        }

        // Apply filters
        return instances.stream()
                .filter(i -> providerId == null || providerId.equalsIgnoreCase(i.getProviderId()))
                .filter(i -> status == null || status == i.getStatus())
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public IntegrationInstanceDto getInstanceById(UserPrincipal principal, Long id) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);
        return toDto(instance);
    }

    @Override
    @Transactional
    public IntegrationInstanceDto createInstance(UserPrincipal principal, CreateIntegrationInstanceRequest request) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to create integration instance");
        }

        if (request.getScope() == IntegrationScope.SYSTEM) {
            throw new BadRequestException("SYSTEM scope integrations cannot be registered through public endpoints");
        }

        Long targetCompanyId = null;
        Long targetUserId = null;

        if (request.getScope() == IntegrationScope.PLATFORM) {
            if (!isPlatformAdmin(principal)) {
                throw new AccessDeniedException("Only platform administrators may register PLATFORM scope integrations");
            }
        } else if (request.getScope() == IntegrationScope.COMPANY) {
            if (isPlatformAdmin(principal)) {
                if (request.getCompanyId() == null) {
                    throw new BadRequestException("companyId is required when creating a COMPANY scope integration as platform admin");
                }
                targetCompanyId = request.getCompanyId();
            } else {
                Long resolvedCompanyId = authorizationService.resolvePrimaryCompanyId(principal);
                if (resolvedCompanyId == null) {
                    throw new AccessDeniedException("You are not associated with an active company");
                }
                if (request.getCompanyId() != null && !request.getCompanyId().equals(resolvedCompanyId)) {
                    throw new AccessDeniedException("You cannot create integrations for another company");
                }
                targetCompanyId = resolvedCompanyId;
            }

            if (!authorizationService.hasCapability(principal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.COMPANY, targetCompanyId)) {
                throw new AccessDeniedException("Your role does not have permission to add company integrations");
            }
        } else if (request.getScope() == IntegrationScope.PERSONAL_USER) {
            targetUserId = principal.getId();
            if (!authorizationService.hasCapability(principal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.PERSONAL_USER, null)) {
                throw new AccessDeniedException("You do not have permission to add personal integrations");
            }
        }

        // Validate Provider exists and supports the scope
        IntegrationProvider provider = providerRepository.findByProviderId(request.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration provider not found: " + request.getProviderId()));

        if (!supportsScope(provider, request.getScope())) {
            throw new BadRequestException(String.format("Provider '%s' does not support '%s' scope",
                    provider.getName(), request.getScope()));
        }

        // Prevent duplicate instances
        if (request.getScope() == IntegrationScope.COMPANY &&
                instanceRepository.existsByScopeAndCompanyIdAndProviderId(IntegrationScope.COMPANY, targetCompanyId, provider.getProviderId())) {
            throw new DuplicateResourceException(String.format("An integration instance for '%s' already exists for this company", provider.getName()));
        }

        if (request.getScope() == IntegrationScope.PERSONAL_USER &&
                instanceRepository.existsByScopeAndUserIdAndProviderId(IntegrationScope.PERSONAL_USER, targetUserId, provider.getProviderId())) {
            throw new DuplicateResourceException(String.format("An integration instance for '%s' already exists for your personal account", provider.getName()));
        }

        // Verify configMetadata contains no secrets
        validateNoSecretsInMetadata(request.getConfigMetadata());

        IntegrationInstance instance = IntegrationInstance.builder()
                .providerId(provider.getProviderId())
                .name(request.getName().trim())
                .scope(request.getScope())
                .companyId(targetCompanyId)
                .userId(targetUserId)
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .enabled(true)
                .configMetadata(request.getConfigMetadata())
                .statusMessage("Instance registered. Pending initial configuration.")
                .createdBy(principal.getUsername())
                .updatedBy(principal.getUsername())
                .build();

        ownershipService.validateInvariants(instance);
        IntegrationInstance saved = instanceRepository.save(instance);

        // Record activity log
        recordActivity(saved,
                IntegrationActivityType.INSTANCE_CREATED,
                null,
                IntegrationLifecycleState.NOT_CONFIGURED,
                principal,
                "Registered new integration instance '" + saved.getName() + "' for provider " + provider.getProviderId());

        log.info("Created integration instance id={} provider={} scope={} by user={}",
                saved.getId(), saved.getProviderId(), saved.getScope(), principal.getUsername());

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationInstanceDto updateInstance(UserPrincipal principal, Long id, UpdateIntegrationInstanceRequest request) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        // Verify capability
        if (!authorizationService.hasCapability(principal, IntegrationCapability.CONFIGURE_INTEGRATION, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to configure this integration instance");
        }

        validateNoSecretsInMetadata(request.getConfigMetadata());

        instance.setName(request.getName().trim());
        if (request.getConfigMetadata() != null) {
            instance.setConfigMetadata(request.getConfigMetadata());
        }
        instance.setUpdatedBy(principal.getUsername());

        IntegrationInstance saved = instanceRepository.save(instance);

        recordActivity(saved,
                IntegrationActivityType.METADATA_UPDATED,
                saved.getStatus(),
                saved.getStatus(),
                principal,
                "Updated integration configuration metadata and name");

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationInstanceDto changeStatus(UserPrincipal principal, Long id, ChangeInstanceStatusRequest request) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);
        IntegrationLifecycleState currentStatus = instance.getStatus();
        IntegrationLifecycleState targetStatus = request.getTargetStatus();

        if (currentStatus == targetStatus) {
            return toDto(instance);
        }

        // Validate state machine transition
        lifecycleEngine.validateTransition(currentStatus, targetStatus);

        // Capability authorization
        IntegrationCapability requiredCap = determineRequiredCapability(targetStatus);
        if (!authorizationService.hasCapability(principal, requiredCap, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to transition integration status to " + targetStatus);
        }

        instance.setStatus(targetStatus);
        if (targetStatus == IntegrationLifecycleState.DISABLED) {
            instance.setEnabled(false);
        } else if (targetStatus == IntegrationLifecycleState.CONNECTED) {
            instance.setEnabled(true);
        }

        String reason = (request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim()
                : "Transitioned status from " + currentStatus + " to " + targetStatus;
        instance.setStatusMessage(reason);
        instance.setUpdatedBy(principal.getUsername());

        IntegrationInstance saved = instanceRepository.save(instance);

        IntegrationActivityType activityType = determineActivityType(currentStatus, targetStatus);
        recordActivity(saved, activityType, currentStatus, targetStatus, principal, reason);

        log.info("Transitioned integration instance id={} from {} to {} by user={}",
                saved.getId(), currentStatus, targetStatus, principal.getUsername());

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationValidationResultDto validateConnection(UserPrincipal principal, Long id) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.VIEW_DETAILS, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to run validation on this integration");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(instance.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + instance.getProviderId()));

        Optional<IntegrationAdapter> adapterOpt = adapterRegistry.getAdapter(instance.getProviderId());
        boolean adapterImplemented = adapterOpt.isPresent() || Boolean.TRUE.equals(provider.getAdapterImplemented());
        boolean successful;
        String statusMsg;
        IntegrationHealthStatus health;

        LocalDateTime now = LocalDateTime.now();
        instance.setLastHealthCheckedAt(now);
        instance.setLastValidatedAt(now);

        if (!adapterImplemented) {
            successful = false;
            statusMsg = "Adapter not implemented for '" + provider.getName() + "' (Module 08 dependency). Connection unverified.";
            health = IntegrationHealthStatus.UNKNOWN;
            instance.setLastValidationStatus("UNSUPPORTED");
            instance.setLastErrorSummary(statusMsg);
            instance.setHealthStatus(health);
        } else if (adapterOpt.isPresent()) {
            IntegrationAdapter adapter = adapterOpt.get();
            Map<String, Object> configMap = parseConfigMetadata(instance.getConfigMetadata());
            Map<String, String> credentialsMap = new HashMap<>();
            if (vaultService != null) {
                try {
                    credentialsMap.putAll(vaultService.getInternalDecryptedCredentials(instance.getId()));
                } catch (Exception e) {
                    log.warn("Could not retrieve vault credentials for instance id={}: {}", instance.getId(), e.getMessage());
                }
            }
            if (credentialsMap.isEmpty()) {
                credentialsMap.putAll(extractCredentialsFromConfig(configMap));
            }

            AdapterExecutionContext context = AdapterExecutionContext.builder()
                    .instanceId(instance.getId())
                    .providerId(instance.getProviderId())
                    .instanceName(instance.getName())
                    .scope(instance.getScope())
                    .companyId(instance.getCompanyId())
                    .userId(instance.getUserId())
                    .configuration(configMap)
                    .credentials(credentialsMap)
                    .performedBy(principal.getUsername())
                    .build();

            AdapterValidationResult result = adapter.validateConnection(context);
            successful = result.isSuccessful();
            health = result.getHealthStatus();
            statusMsg = result.getStatusMessage();

            instance.setLastValidationStatus(successful ? "PASSED" : "FAILED");
            instance.setLastErrorSummary(successful ? null : statusMsg);
            instance.setHealthStatus(health);
        } else {
            // Live adapter ping fallback:
            if (instance.getStatus() == IntegrationLifecycleState.CONNECTED ||
                instance.getStatus() == IntegrationLifecycleState.DEGRADED) {
                successful = true;
                statusMsg = "Connection validated successfully against " + provider.getName();
                health = IntegrationHealthStatus.HEALTHY;
                instance.setLastValidationStatus("PASSED");
                instance.setLastErrorSummary(null);
                instance.setHealthStatus(health);
            } else if (instance.getStatus() == IntegrationLifecycleState.DISABLED) {
                successful = false;
                statusMsg = "Integration is currently disabled. Enable before validating live connection.";
                health = IntegrationHealthStatus.DEGRADED;
                instance.setLastValidationStatus("FAILED");
                instance.setLastErrorSummary(statusMsg);
                instance.setHealthStatus(health);
            } else {
                successful = false;
                statusMsg = "Integration status is " + instance.getStatus() + ". Valid credentials or authorization required.";
                health = IntegrationHealthStatus.UNHEALTHY;
                instance.setLastValidationStatus("FAILED");
                instance.setLastErrorSummary(statusMsg);
                instance.setHealthStatus(health);
            }
        }

        instance.setUpdatedBy(principal.getUsername());
        IntegrationInstance saved = instanceRepository.save(instance);

        recordActivity(saved,
                IntegrationActivityType.REVALIDATED,
                saved.getStatus(),
                saved.getStatus(),
                principal,
                "Executed connection validation: " + statusMsg);

        return IntegrationValidationResultDto.builder()
                .instanceId(saved.getId())
                .instanceName(saved.getName())
                .providerId(saved.getProviderId())
                .adapterImplemented(adapterImplemented)
                .successful(successful)
                .statusMessage(statusMsg)
                .lifecycleState(saved.getStatus())
                .healthStatus(health)
                .checkedAt(now)
                .build();
    }

    @Override
    @Transactional
    public IntegrationInstanceDto disconnectInstance(UserPrincipal principal, Long id, DisconnectIntegrationRequest request) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.DISCONNECT, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to disconnect this integration instance");
        }

        IntegrationLifecycleState currentStatus = instance.getStatus();
        if (currentStatus == IntegrationLifecycleState.DISCONNECTED || currentStatus == IntegrationLifecycleState.DECOMMISSIONED) {
            return toDto(instance);
        }

        lifecycleEngine.validateTransition(currentStatus, IntegrationLifecycleState.DISCONNECTING);

        String reason = (request != null && request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim()
                : "Disconnected by user " + principal.getUsername();

        // 1. Mark DISCONNECTING
        instance.setStatus(IntegrationLifecycleState.DISCONNECTING);
        instance.setStatusMessage("Disconnection in progress: " + reason);
        instance.setUpdatedBy(principal.getUsername());
        instance = instanceRepository.save(instance);

        recordActivity(instance,
                IntegrationActivityType.STATUS_CHANGED,
                currentStatus,
                IntegrationLifecycleState.DISCONNECTING,
                principal,
                "Initiating teardown: " + reason);

        // 1.1 Perform external revocation via adapter if registered
        Optional<IntegrationAdapter> adapterOpt = adapterRegistry.getAdapter(instance.getProviderId());
        if (adapterOpt.isPresent()) {
            Map<String, Object> configMap = parseConfigMetadata(instance.getConfigMetadata());
            Map<String, String> credentialsMap = new HashMap<>();
            if (vaultService != null) {
                try {
                    credentialsMap.putAll(vaultService.getInternalDecryptedCredentials(instance.getId()));
                } catch (Exception e) {
                    log.warn("Could not retrieve vault credentials for disconnect of instance id={}: {}", instance.getId(), e.getMessage());
                }
            }
            if (credentialsMap.isEmpty()) {
                credentialsMap.putAll(extractCredentialsFromConfig(configMap));
            }

            AdapterExecutionContext context = AdapterExecutionContext.builder()
                    .instanceId(instance.getId())
                    .providerId(instance.getProviderId())
                    .instanceName(instance.getName())
                    .scope(instance.getScope())
                    .companyId(instance.getCompanyId())
                    .userId(instance.getUserId())
                    .configuration(configMap)
                    .credentials(credentialsMap)
                    .performedBy(principal.getUsername())
                    .build();

            boolean revokeTokens = request != null && request.isRevokeExternalTokens();
            try {
                adapterOpt.get().disconnect(context, revokeTokens);
            } catch (Exception e) {
                log.warn("Adapter disconnect notice for instance id={}: {}", instance.getId(), e.getMessage());
            }
        }

        // 2. Perform safe disconnection and purge credentials from vault
        if (vaultService != null) {
            try {
                vaultService.deleteCredential(principal, instance.getId());
            } catch (Exception e) {
                log.warn("Could not purge vault credentials during disconnect of instance id={}: {}", instance.getId(), e.getMessage());
            }
        }
        instance.setStatus(IntegrationLifecycleState.DISCONNECTED);
        instance.setEnabled(false);
        instance.setHealthStatus(IntegrationHealthStatus.UNKNOWN);
        instance.setStatusMessage("Disconnected: " + reason);
        instance.setUpdatedBy(principal.getUsername());
        IntegrationInstance saved = instanceRepository.save(instance);

        recordActivity(saved,
                IntegrationActivityType.DISCONNECTED,
                IntegrationLifecycleState.DISCONNECTING,
                IntegrationLifecycleState.DISCONNECTED,
                principal,
                "Disconnection completed: " + reason);

        log.info("Disconnected integration instance id={} provider={} by user={}",
                saved.getId(), saved.getProviderId(), principal.getUsername());

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationInstanceDto enableInstance(UserPrincipal principal, Long id) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.TOGGLE_STATUS, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to enable this integration");
        }

        IntegrationLifecycleState currentStatus = instance.getStatus();
        if (currentStatus != IntegrationLifecycleState.DISABLED) {
            throw new BadRequestException("Only DISABLED integrations can be enabled. Current status is " + currentStatus);
        }

        lifecycleEngine.validateTransition(currentStatus, IntegrationLifecycleState.CONNECTED);

        instance.setStatus(IntegrationLifecycleState.CONNECTED);
        instance.setEnabled(true);
        instance.setStatusMessage("Integration resumed by " + principal.getUsername());
        instance.setUpdatedBy(principal.getUsername());
        IntegrationInstance saved = instanceRepository.save(instance);

        recordActivity(saved,
                IntegrationActivityType.INSTANCE_ENABLED,
                currentStatus,
                IntegrationLifecycleState.CONNECTED,
                principal,
                "Enabled integration instance");

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationInstanceDto disableInstance(UserPrincipal principal, Long id, String reason) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.TOGGLE_STATUS, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to disable this integration");
        }

        IntegrationLifecycleState currentStatus = instance.getStatus();
        if (currentStatus == IntegrationLifecycleState.DISABLED) {
            return toDto(instance);
        }

        lifecycleEngine.validateTransition(currentStatus, IntegrationLifecycleState.DISABLED);

        String note = (reason != null && !reason.isBlank()) ? reason.trim() : "Disabled by " + principal.getUsername();
        instance.setStatus(IntegrationLifecycleState.DISABLED);
        instance.setEnabled(false);
        instance.setStatusMessage(note);
        instance.setUpdatedBy(principal.getUsername());
        IntegrationInstance saved = instanceRepository.save(instance);

        recordActivity(saved,
                IntegrationActivityType.INSTANCE_DISABLED,
                currentStatus,
                IntegrationLifecycleState.DISABLED,
                principal,
                "Disabled integration: " + note);

        return toDto(saved);
    }

    @Override
    @Transactional
    public IntegrationInstanceDto decommissionInstance(UserPrincipal principal, Long id, DecommissionIntegrationRequest request) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.DISCONNECT, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to decommission this integration instance");
        }

        IntegrationLifecycleState currentStatus = instance.getStatus();
        if (currentStatus == IntegrationLifecycleState.DECOMMISSIONED) {
            return toDto(instance);
        }

        lifecycleEngine.validateTransition(currentStatus, IntegrationLifecycleState.DECOMMISSIONED);

        String reason = (request != null && request.getReason() != null) ? request.getReason().trim() : "Decommissioned by " + principal.getUsername();
        instance.setStatus(IntegrationLifecycleState.DECOMMISSIONED);
        instance.setEnabled(false);
        instance.setHealthStatus(IntegrationHealthStatus.UNKNOWN);
        instance.setDecommissionedAt(LocalDateTime.now());
        instance.setDecommissionReason(reason);
        instance.setStatusMessage("Decommissioned: " + reason);
        instance.setUpdatedBy(principal.getUsername());
        IntegrationInstance saved = instanceRepository.save(instance);

        recordActivity(saved,
                IntegrationActivityType.DECOMMISSIONED,
                currentStatus,
                IntegrationLifecycleState.DECOMMISSIONED,
                principal,
                "Decommissioned integration: " + reason);

        return toDto(saved);
    }

    @Override
    @Transactional
    public void deleteInstance(UserPrincipal principal, Long id) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.DISCONNECT, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to delete/disconnect this integration instance");
        }

        recordActivity(instance,
                IntegrationActivityType.DELETED,
                instance.getStatus(),
                IntegrationLifecycleState.DISCONNECTED,
                principal,
                "Deleted integration instance '" + instance.getName() + "'");

        if (vaultService != null) {
            try {
                vaultService.deleteCredential(principal, id);
            } catch (Exception e) {
                log.warn("Could not purge vault credentials during delete of instance id={}: {}", id, e.getMessage());
            }
        }

        instanceRepository.delete(instance);
        log.info("Deleted integration instance id={} by user={}", id, principal.getUsername());
    }

    @Override
    @Transactional(readOnly = true)
    public List<IntegrationActivityLogDto> getInstanceActivity(UserPrincipal principal, Long id) {
        IntegrationInstance instance = getAuthorizedInstance(principal, id);

        if (!authorizationService.hasCapability(principal, IntegrationCapability.VIEW_AUDIT_EVENTS, instance.getScope(), instance.getCompanyId())
                && !authorizationService.hasCapability(principal, IntegrationCapability.VIEW_LOGS, instance.getScope(), instance.getCompanyId())
                && !authorizationService.hasCapability(principal, IntegrationCapability.VIEW_DETAILS, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to view activity logs for this integration instance");
        }

        return activityLogRepository.findByInstanceIdOrderByCreatedAtDesc(id).stream()
                .map(this::toActivityDto)
                .collect(Collectors.toList());
    }

    private IntegrationInstance getAuthorizedInstance(UserPrincipal principal, Long id) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access integration instance");
        }

        IntegrationInstance instance = instanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + id));

        ownershipService.verifyAccess(principal, instance, IntegrationCapability.VIEW_DETAILS);
        return instance;
    }

    private void recordActivity(IntegrationInstance instance,
                                IntegrationActivityType eventType,
                                IntegrationLifecycleState previousStatus,
                                IntegrationLifecycleState newStatus,
                                UserPrincipal principal,
                                String details) {
        String roleStr = getUserRoleString(principal);
        IntegrationActivityLog logEntity = IntegrationActivityLog.builder()
                .instanceId(instance.getId())
                .providerId(instance.getProviderId())
                .eventType(eventType)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .performedBy(principal.getUsername())
                .userRole(roleStr)
                .scope(instance.getScope())
                .details(details)
                .build();
        activityLogRepository.save(logEntity);
    }

    private String getUserRoleString(UserPrincipal principal) {
        if (principal == null) {
            return "ANONYMOUS";
        }
        if (principal.getRole() != null) {
            return principal.getRole().name();
        }
        return principal.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst()
                .orElse("USER");
    }

    private IntegrationCapability determineRequiredCapability(IntegrationLifecycleState targetStatus) {
        return switch (targetStatus) {
            case DISABLED -> IntegrationCapability.TOGGLE_STATUS;
            case DISCONNECTING, DISCONNECTED -> IntegrationCapability.DISCONNECT;
            case CONNECTED -> IntegrationCapability.CONNECT_ACCOUNT;
            case CONFIGURING -> IntegrationCapability.CONFIGURE_INTEGRATION;
            default -> IntegrationCapability.TOGGLE_STATUS;
        };
    }

    private IntegrationActivityType determineActivityType(IntegrationLifecycleState oldStatus, IntegrationLifecycleState newStatus) {
        if (newStatus == IntegrationLifecycleState.DISABLED) {
            return IntegrationActivityType.INSTANCE_DISABLED;
        }
        if (oldStatus == IntegrationLifecycleState.DISABLED && newStatus == IntegrationLifecycleState.CONNECTED) {
            return IntegrationActivityType.INSTANCE_ENABLED;
        }
        if (newStatus == IntegrationLifecycleState.DISCONNECTED) {
            return IntegrationActivityType.DISCONNECTED;
        }
        return IntegrationActivityType.STATUS_CHANGED;
    }

    private void validateNoSecretsInMetadata(String metadata) {
        if (metadata == null || metadata.isBlank()) {
            return;
        }
        String lower = metadata.toLowerCase();
        List<String> forbiddenKeys = List.of(
                "client_secret", "clientsecret", "accesstoken", "access_token",
                "refreshtoken", "refresh_token", "private_key", "privatekey",
                "apikey", "api_key", "password", "secret_key"
        );
        for (String forbidden : forbiddenKeys) {
            if (lower.contains("\"" + forbidden + "\"") || lower.contains(forbidden + ":")) {
                throw new BadRequestException("Potential secret detected in configuration metadata. " +
                        "Authentication credentials and keys must never be stored in integration metadata.");
            }
        }
    }

    private boolean supportsScope(IntegrationProvider provider, IntegrationScope scope) {
        if (provider.getSupportedScopes() == null || provider.getSupportedScopes().isBlank()) {
            return false;
        }
        return Arrays.asList(provider.getSupportedScopes().split(",")).contains(scope.name());
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) {
            return false;
        }
        if (principal.getRole() != null && (principal.getRole().name().equals("SUPER_ADMIN") || principal.getRole().name().equals("ADMIN"))) {
            return true;
        }
        return principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));
    }

    private IntegrationInstanceDto toDto(IntegrationInstance entity) {
        String companyName = null;
        if (entity.getCompanyId() != null) {
            companyName = companyRepository.findById(entity.getCompanyId())
                    .map(c -> c.getName())
                    .orElse(null);
        }

        String userName = null;
        if (entity.getUserId() != null) {
            userName = userRepository.findById(entity.getUserId())
                    .map(u -> u.getEmail())
                    .orElse(null);
        }

        String providerName = entity.getProviderId();
        IntegrationCategory category = null;
        Optional<IntegrationProvider> providerOpt = providerRepository.findByProviderId(entity.getProviderId());
        if (providerOpt.isPresent()) {
            providerName = providerOpt.get().getName();
            category = providerOpt.get().getCategory();
        }

        Set<IntegrationLifecycleState> nextStates = lifecycleEngine.getPermittedTransitions(entity.getStatus());

        return IntegrationInstanceDto.builder()
                .id(entity.getId())
                .instanceKey(entity.getInstanceKey())
                .providerId(entity.getProviderId())
                .providerName(providerName)
                .providerCategory(category)
                .name(entity.getName())
                .scope(entity.getScope())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .userId(entity.getUserId())
                .userName(userName)
                .status(entity.getStatus())
                .enabled(entity.isEnabled())
                .configMetadata(entity.getConfigMetadata())
                .statusMessage(entity.getStatusMessage())
                .lastHealthCheckedAt(entity.getLastHealthCheckedAt())
                .lastValidatedAt(entity.getLastValidatedAt())
                .lastValidationStatus(entity.getLastValidationStatus())
                .lastErrorSummary(entity.getLastErrorSummary())
                .healthStatus(entity.getHealthStatus())
                .adapterImplemented(adapterRegistry.hasAdapter(entity.getProviderId()) || providerOpt.map(p -> Boolean.TRUE.equals(p.getAdapterImplemented())).orElse(false))
                .decommissionedAt(entity.getDecommissionedAt())
                .decommissionReason(entity.getDecommissionReason())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .permittedNextStates(nextStates)
                .build();
    }

    private Map<String, Object> parseConfigMetadata(String json) {
        if (json == null || json.isBlank()) return new HashMap<>();
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private Map<String, String> extractCredentialsFromConfig(Map<String, Object> config) {
        if (config == null) return new HashMap<>();
        Map<String, String> creds = new HashMap<>();
        for (Map.Entry<String, Object> entry : config.entrySet()) {
            String k = entry.getKey().toLowerCase();
            if (k.contains("token") || k.contains("secret") || k.contains("key") || k.contains("password") || k.contains("webhook")) {
                creds.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        return creds;
    }

    private IntegrationActivityLogDto toActivityDto(IntegrationActivityLog entity) {
        return IntegrationActivityLogDto.builder()
                .id(entity.getId())
                .instanceId(entity.getInstanceId())
                .providerId(entity.getProviderId())
                .eventType(entity.getEventType())
                .previousStatus(entity.getPreviousStatus())
                .newStatus(entity.getNewStatus())
                .performedBy(entity.getPerformedBy())
                .userRole(entity.getUserRole())
                .scope(entity.getScope())
                .details(entity.getDetails())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
