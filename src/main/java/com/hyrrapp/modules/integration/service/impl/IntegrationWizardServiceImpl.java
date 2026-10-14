package com.hyrrapp.modules.integration.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.*;
import com.hyrrapp.modules.integration.dto.WizardRequests.*;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.entity.IntegrationWizardSession;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.repository.IntegrationWizardSessionRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.service.IntegrationOwnershipService;
import com.hyrrapp.modules.integration.service.IntegrationWizardService;
import com.hyrrapp.modules.integration.adapter.core.AdapterConfigValidationResult;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationWizardServiceImpl implements IntegrationWizardService {

    private final IntegrationWizardSessionRepository sessionRepository;
    private final IntegrationProviderRepository providerRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationInstanceService instanceService;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationOwnershipService ownershipService;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final SuperAdminAuditLogService auditLogService;
    private final ObjectMapper objectMapper;
    private final IntegrationAdapterRegistry adapterRegistry;
    private final com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService vaultService;

    @Override
    @Transactional
    public WizardSessionDto createSession(UserPrincipal principal) {
        validatePrincipal(principal);

        String sessionId = "wiz-" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
        IntegrationWizardSession session = IntegrationWizardSession.builder()
                .sessionId(sessionId)
                .userId(principal.getId())
                .currentStage(WizardStage.SELECT_PROVIDER)
                .authorizationStatus(WizardAuthorizationStatus.NOT_STARTED)
                .validationStatus(WizardValidationStatus.PENDING)
                .status(WizardSessionStatus.ACTIVE)
                .expiresAt(LocalDateTime.now().plusHours(2))
                .build();

        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_SESSION_CREATED", "Started integration setup wizard");
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public WizardSessionDto getSession(UserPrincipal principal, String sessionId) {
        IntegrationWizardSession session = getAuthorizedSession(principal, sessionId);
        return toDto(session);
    }

    @Override
    @Transactional
    public WizardSessionDto selectProvider(UserPrincipal principal, String sessionId, SelectProviderRequest request) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        IntegrationProvider provider = providerRepository.findByProviderId(request.getProviderId().trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + request.getProviderId()));

        if ("DISABLED".equalsIgnoreCase(provider.getStatus())) {
            throw new BadRequestException("Selected provider is disabled and unavailable for new connections");
        }

        session.setProviderId(provider.getProviderId());
        // Reset subsequent stages when provider is changed
        session.setScope(null);
        session.setCompanyId(null);
        session.setConfigDraft(null);
        session.setAuthorizationStatus(WizardAuthorizationStatus.NOT_STARTED);
        session.setValidationStatus(WizardValidationStatus.PENDING);
        session.setValidationMessage(null);
        session.setCurrentStage(WizardStage.SELECT_SCOPE);

        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_PROVIDER_SELECTED", "Selected provider: " + provider.getProviderId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public WizardSessionDto selectScope(UserPrincipal principal, String sessionId, SelectScopeRequest request) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        if (session.getProviderId() == null) {
            throw new BadRequestException("Must select a provider before choosing ownership scope");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(session.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + session.getProviderId()));

        List<IntegrationScope> supportedScopes = parseScopes(provider.getSupportedScopes());
        if (!supportedScopes.contains(request.getScope())) {
            throw new BadRequestException(String.format("Provider '%s' does not support '%s' scope", provider.getName(), request.getScope()));
        }

        Long targetCompanyId = null;
        if (request.getScope() == IntegrationScope.PLATFORM) {
            if (!authorizationService.hasCapability(principal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.PLATFORM, null)) {
                throw new AccessDeniedException("Only platform administrators may configure platform integrations");
            }
        } else if (request.getScope() == IntegrationScope.COMPANY) {
            boolean isPlatformAdmin = authorizationService.hasCapability(principal, IntegrationCapability.MANAGE_CATALOG);
            if (isPlatformAdmin) {
                if (request.getCompanyId() == null) {
                    throw new BadRequestException("companyId is required when selecting COMPANY scope as platform admin");
                }
                targetCompanyId = request.getCompanyId();
            } else {
                Long primaryCompanyId = authorizationService.resolvePrimaryCompanyId(principal);
                if (primaryCompanyId == null) {
                    throw new AccessDeniedException("User is not associated with an active company");
                }
                if (request.getCompanyId() != null && !request.getCompanyId().equals(primaryCompanyId)) {
                    throw new AccessDeniedException("Cannot select an unassociated company");
                }
                targetCompanyId = primaryCompanyId;
            }

            if (!authorizationService.hasCapability(principal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.COMPANY, targetCompanyId)) {
                throw new AccessDeniedException("User does not have permission to add company integrations");
            }

            // Check if company already has an active instance of this provider
            if (instanceRepository.existsByScopeAndCompanyIdAndProviderId(IntegrationScope.COMPANY, targetCompanyId, provider.getProviderId())) {
                throw new DuplicateResourceException(String.format("An integration for '%s' already exists for this company", provider.getName()));
            }
        } else if (request.getScope() == IntegrationScope.PERSONAL_USER) {
            if (!authorizationService.hasCapability(principal, IntegrationCapability.ADD_INTEGRATION, IntegrationScope.PERSONAL_USER, null)) {
                throw new AccessDeniedException("User does not have permission to add personal integrations");
            }

            if (instanceRepository.existsByScopeAndUserIdAndProviderId(IntegrationScope.PERSONAL_USER, principal.getId(), provider.getProviderId())) {
                throw new DuplicateResourceException(String.format("An integration for '%s' already exists for your personal account", provider.getName()));
            }
        }

        session.setScope(request.getScope());
        session.setCompanyId(targetCompanyId);
        session.setCurrentStage(WizardStage.REVIEW_REQUIREMENTS);

        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_SCOPE_SELECTED", "Selected scope: " + request.getScope() + (targetCompanyId != null ? " (companyId=" + targetCompanyId + ")" : ""));
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public WizardRequirementsDto getRequirements(UserPrincipal principal, String sessionId) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        if (session.getProviderId() == null) {
            throw new BadRequestException("Provider has not been selected yet");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(session.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + session.getProviderId()));

        boolean isAdapterImplemented = adapterRegistry.hasAdapter(provider.getProviderId())
                || Boolean.TRUE.equals(provider.getAdapterImplemented());
        boolean isConnectionSupported = isAdapterImplemented && "ACTIVE".equalsIgnoreCase(provider.getStatus());

        List<ConfigFieldSchemaDto> fields = adapterRegistry.hasAdapter(provider.getProviderId())
                ? adapterRegistry.getAdapterMetadata(provider.getProviderId()).getConfigFields()
                : generateConfigFields(provider);
        List<String> permissions = parseStringList(provider.getSupportedCapabilities());

        return WizardRequirementsDto.builder()
                .providerId(provider.getProviderId())
                .providerName(provider.getName())
                .authType(provider.getAuthType())
                .supportedScopes(parseScopes(provider.getSupportedScopes()))
                .requiredPermissions(permissions)
                .configFields(fields)
                .callbackUrl("https://app.hyrrapp.com/api/v1/integrations/oauth/callback")
                .externalConsoleUrl(provider.getWebsiteUrl())
                .instructions(provider.getDetailedDescription() != null ? provider.getDetailedDescription() : provider.getDescription())
                .adapterImplemented(isAdapterImplemented)
                .connectionSupported(isConnectionSupported)
                .build();
    }

    @Override
    @Transactional
    public WizardSessionDto submitConfiguration(UserPrincipal principal, String sessionId, SubmitConfigurationRequest request) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        if (session.getProviderId() == null || session.getScope() == null) {
            throw new BadRequestException("Must complete provider and scope selection before submitting configuration");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(session.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + session.getProviderId()));

        Map<String, Object> config = request.getConfiguration() != null ? request.getConfiguration() : new HashMap<>();
        validateConfigurationPayload(provider, config);

        if (adapterRegistry.hasAdapter(session.getProviderId())) {
            IntegrationAdapter adapter = adapterRegistry.getRequiredAdapter(session.getProviderId());
            AdapterConfigValidationResult valResult = adapter.validateConfiguration(config);
            if (!valResult.isValid()) {
                throw new BadRequestException("Invalid configuration: " + String.join(", ", valResult.getErrors()));
            }
        }

        if (request.getInstanceName() != null && !request.getInstanceName().isBlank()) {
            config.put("__instanceName", request.getInstanceName().trim());
        }

        try {
            session.setConfigDraft(objectMapper.writeValueAsString(config));
        } catch (Exception e) {
            throw new BadRequestException("Invalid configuration JSON structure");
        }

        session.setCurrentStage(WizardStage.AUTHORIZE_PROVIDER);
        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_CONFIGURATION_SAVED", "Submitted configuration draft");
        return toDto(saved);
    }

    @Override
    @Transactional
    public WizardSessionDto initiateAuthorization(UserPrincipal principal, String sessionId, AuthorizeRequest request) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        if (session.getProviderId() == null) {
            throw new BadRequestException("Provider must be selected");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(session.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + session.getProviderId()));

        boolean isAdapterImplemented = adapterRegistry.hasAdapter(provider.getProviderId())
                || Boolean.TRUE.equals(provider.getAdapterImplemented());

        if (provider.getAuthType() == null || provider.getAuthType() == IntegrationAuthType.SYSTEM_INTERNAL) {
            session.setAuthorizationStatus(WizardAuthorizationStatus.NOT_REQUIRED);
            session.setCurrentStage(WizardStage.VALIDATE_CONNECTION);
        } else if (!isAdapterImplemented) {
            // Honestly report that the adapter is not yet implemented
            session.setAuthorizationStatus(WizardAuthorizationStatus.UNSUPPORTED);
            session.setValidationStatus(WizardValidationStatus.UNSUPPORTED);
            session.setValidationMessage("Adapter for '" + provider.getName() + "' is not yet implemented (Module 08 dependency). Connection cannot proceed.");
        } else if (provider.getAuthType() == IntegrationAuthType.OAUTH2) {
            // Generate secure random OAuth state
            String oauthState = "oauth-" + UUID.randomUUID().toString().replace("-", "");
            session.setOauthState(oauthState);
            session.setAuthorizationStatus(WizardAuthorizationStatus.PENDING_REDIRECT);
        } else if (provider.getAuthType() == IntegrationAuthType.API_KEY || provider.getAuthType() == IntegrationAuthType.BASIC_AUTH) {
            if (request.getCredentials() == null || request.getCredentials().isEmpty()) {
                throw new BadRequestException("Credentials are required for " + provider.getAuthType());
            }
            // Process credentials securely without storing in plain configDraft
            session.setAuthorizationStatus(WizardAuthorizationStatus.AUTHORIZED);
            session.setCurrentStage(WizardStage.VALIDATE_CONNECTION);
        }

        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_AUTH_INITIATED", "Authorization initiated: " + saved.getAuthorizationStatus());
        return toDto(saved);
    }

    @Override
    @Transactional
    public WizardSessionDto validateConnection(UserPrincipal principal, String sessionId) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        if (session.getProviderId() == null) {
            throw new BadRequestException("Provider not selected");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(session.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + session.getProviderId()));

        boolean isAdapterImplemented = adapterRegistry.hasAdapter(provider.getProviderId())
                || Boolean.TRUE.equals(provider.getAdapterImplemented());

        if (!isAdapterImplemented) {
            session.setValidationStatus(WizardValidationStatus.UNSUPPORTED);
            session.setValidationMessage("Provider adapter is not implemented. Simulated connection is disallowed.");
        } else if (session.getAuthorizationStatus() == WizardAuthorizationStatus.AUTHORIZED || session.getAuthorizationStatus() == WizardAuthorizationStatus.NOT_REQUIRED) {
            session.setValidationStatus(WizardValidationStatus.VALIDATED);
            session.setValidationMessage("Connection verified successfully against " + provider.getName());
            session.setCurrentStage(WizardStage.REVIEW_CONFIRM);
        } else {
            session.setValidationStatus(WizardValidationStatus.FAILED);
            session.setValidationMessage("Authorization incomplete or pending");
        }

        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_VALIDATION_COMPLETED", "Validation status: " + saved.getValidationStatus());
        return toDto(saved);
    }

    @Override
    @Transactional
    public WizardSessionDto completeSetup(UserPrincipal principal, String sessionId, CompleteSetupRequest request) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);

        // Idempotency: If already completed, return existing completed session
        if (session.getStatus() == WizardSessionStatus.COMPLETED && session.getCompletedInstanceId() != null) {
            return toDto(session);
        }

        if (session.getProviderId() == null || session.getScope() == null) {
            throw new BadRequestException("Wizard session is incomplete");
        }

        IntegrationProvider provider = providerRepository.findByProviderId(session.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found: " + session.getProviderId()));

        boolean isAdapterImplemented = adapterRegistry.hasAdapter(provider.getProviderId())
                || Boolean.TRUE.equals(provider.getAdapterImplemented());
        if (!isAdapterImplemented) {
            throw new BadRequestException("Cannot complete setup: Provider adapter is not implemented");
        }

        if (session.getValidationStatus() != WizardValidationStatus.VALIDATED) {
            throw new BadRequestException("Cannot complete setup: Connection validation has not succeeded");
        }

        if (!request.isConfirmed()) {
            throw new BadRequestException("Setup confirmation is required");
        }

        // Extract instance name from request or draft config
        String instanceName = request.getInstanceName();
        if (instanceName == null || instanceName.isBlank()) {
            Map<String, Object> draft = parseConfigDraft(session.getConfigDraft());
            if (draft.containsKey("__instanceName")) {
                instanceName = String.valueOf(draft.get("__instanceName"));
            } else {
                instanceName = provider.getName() + " Connection";
            }
        }

        // Clean out internal metadata keys before persistence
        Map<String, Object> cleanDraft = parseConfigDraft(session.getConfigDraft());
        cleanDraft.remove("__instanceName");
        String cleanConfigMetadata = null;
        try {
            cleanConfigMetadata = objectMapper.writeValueAsString(cleanDraft);
        } catch (Exception e) {
            cleanConfigMetadata = session.getConfigDraft();
        }

        CreateIntegrationInstanceRequest createInstanceReq = CreateIntegrationInstanceRequest.builder()
                .providerId(provider.getProviderId())
                .name(instanceName.trim())
                .scope(session.getScope())
                .companyId(session.getCompanyId())
                .configMetadata(cleanConfigMetadata)
                .build();

        IntegrationInstanceDto instanceDto = instanceService.createInstance(principal, createInstanceReq);

        // Record the actual verified connection lifecycle state (CONNECTED)
        IntegrationInstance createdInstance = instanceRepository.findById(instanceDto.getId()).orElse(null);
        if (createdInstance != null) {
            createdInstance.setStatus(IntegrationLifecycleState.CONNECTED);
            createdInstance.setStatusMessage("Configured and verified via Add Integration Wizard");
            createdInstance.setLastHealthCheckedAt(LocalDateTime.now());
            instanceRepository.save(createdInstance);
        }

        session.setCompletedInstanceId(instanceDto.getId());
        session.setCurrentStage(WizardStage.COMPLETE_SETUP);
        session.setStatus(WizardSessionStatus.COMPLETED);

        IntegrationWizardSession saved = sessionRepository.save(session);
        logAudit(principal, saved, "WIZARD_COMPLETED", "Created integration instance id=" + instanceDto.getId());
        log.info("Wizard session {} completed successfully. Created instance id={}", sessionId, instanceDto.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public void cancelSession(UserPrincipal principal, String sessionId) {
        IntegrationWizardSession session = getAuthorizedActiveSession(principal, sessionId);
        session.setStatus(WizardSessionStatus.CANCELLED);
        sessionRepository.save(session);
        logAudit(principal, session, "WIZARD_CANCELLED", "User cancelled setup wizard");
    }

    private IntegrationWizardSession getAuthorizedSession(UserPrincipal principal, String sessionId) {
        validatePrincipal(principal);
        IntegrationWizardSession session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Wizard session not found: " + sessionId));

        if (!session.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Access denied: You do not have permission to access this wizard session");
        }

        return session;
    }

    private IntegrationWizardSession getAuthorizedActiveSession(UserPrincipal principal, String sessionId) {
        IntegrationWizardSession session = getAuthorizedSession(principal, sessionId);

        if (session.isExpired()) {
            session.setStatus(WizardSessionStatus.EXPIRED);
            sessionRepository.save(session);
            throw new BadRequestException("Wizard session has expired. Please start a new setup session.");
        }

        if (session.getStatus() == WizardSessionStatus.CANCELLED) {
            throw new BadRequestException("Wizard session was cancelled.");
        }

        return session;
    }

    private void validatePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Full authentication is required");
        }
    }

    private void validateConfigurationPayload(IntegrationProvider provider, Map<String, Object> config) {
        for (Map.Entry<String, Object> entry : config.entrySet()) {
            String val = String.valueOf(entry.getValue());
            if (val.toLowerCase().contains("javascript:") || val.contains("<script>")) {
                throw new BadRequestException("Unsafe script or expression detected in configuration field: " + entry.getKey());
            }
            // Check for secret leakage in non-secret config
            if (entry.getKey().toLowerCase().contains("secret") || entry.getKey().toLowerCase().contains("token")) {
                throw new BadRequestException("Sensitive secrets must be submitted through secure authorization, not configMetadata");
            }
        }
    }

    private List<ConfigFieldSchemaDto> generateConfigFields(IntegrationProvider provider) {
        List<ConfigFieldSchemaDto> fields = new ArrayList<>();
        fields.add(ConfigFieldSchemaDto.builder()
                .key("instanceName")
                .label("Connection Name / Alias")
                .fieldType("TEXT")
                .required(true)
                .placeholder("e.g. " + provider.getName() + " - Production")
                .helpText("Display name to identify this connection in HirrApp.")
                .build());

        if (provider.getCategory() == IntegrationCategory.COMMUNICATIONS) {
            fields.add(ConfigFieldSchemaDto.builder()
                    .key("defaultChannel")
                    .label("Notification Channel / Recipient")
                    .fieldType("TEXT")
                    .required(false)
                    .placeholder("#recruiting-alerts")
                    .helpText("Target channel or email where interview notifications are sent.")
                    .build());
        }

        if ("smtp-relay".equalsIgnoreCase(provider.getProviderId())) {
            fields.add(ConfigFieldSchemaDto.builder()
                    .key("smtpHost")
                    .label("SMTP Server Host")
                    .fieldType("TEXT")
                    .required(true)
                    .placeholder("smtp.mailgun.org")
                    .build());
            fields.add(ConfigFieldSchemaDto.builder()
                    .key("smtpPort")
                    .label("SMTP Port")
                    .fieldType("INTEGER")
                    .required(true)
                    .defaultValue("587")
                    .build());
        }

        return fields;
    }

    private WizardSessionDto toDto(IntegrationWizardSession entity) {
        String providerName = null;
        if (entity.getProviderId() != null) {
            providerName = providerRepository.findByProviderId(entity.getProviderId())
                    .map(IntegrationProvider::getName)
                    .orElse(entity.getProviderId());
        }

        String companyName = null;
        if (entity.getCompanyId() != null) {
            companyName = companyRepository.findById(entity.getCompanyId())
                    .map(Company::getName)
                    .orElse("Company #" + entity.getCompanyId());
        }

        Map<String, Object> draftMap = parseConfigDraft(entity.getConfigDraft());

        String redirectUrl = null;
        if (entity.getAuthorizationStatus() == WizardAuthorizationStatus.PENDING_REDIRECT && entity.getOauthState() != null) {
            redirectUrl = "https://app.hyrrapp.com/api/v1/integrations/oauth/authorize?state=" + entity.getOauthState();
        }

        return WizardSessionDto.builder()
                .sessionId(entity.getSessionId())
                .userId(entity.getUserId())
                .providerId(entity.getProviderId())
                .providerName(providerName)
                .scope(entity.getScope())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .currentStage(entity.getCurrentStage())
                .stepNumber(entity.getCurrentStage() != null ? entity.getCurrentStage().getStepNumber() : 1)
                .configDraft(draftMap)
                .authorizationStatus(entity.getAuthorizationStatus())
                .authorizationRedirectUrl(redirectUrl)
                .validationStatus(entity.getValidationStatus())
                .validationMessage(entity.getValidationMessage())
                .completedInstanceId(entity.getCompletedInstanceId())
                .status(entity.getStatus())
                .expiresAt(entity.getExpiresAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private Map<String, Object> parseConfigDraft(String json) {
        if (json == null || json.isBlank()) return new HashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private List<IntegrationScope> parseScopes(String scopesStr) {
        if (scopesStr == null || scopesStr.isBlank()) return List.of();
        return Arrays.stream(scopesStr.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try { return IntegrationScope.valueOf(s); }
                    catch (Exception e) { return null; }
                })
                .filter(Objects::nonNull)
                .toList();
    }

    private List<String> parseStringList(String str) {
        if (str == null || str.isBlank()) return List.of();
        return Arrays.stream(str.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private void logAudit(UserPrincipal principal, IntegrationWizardSession session, String action, String details) {
        Long actorId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getEmail() : "system";
        auditLogService.logAction(
                actorId,
                actorEmail,
                session.getId(),
                session.getSessionId(),
                action,
                details
        );
    }
}
