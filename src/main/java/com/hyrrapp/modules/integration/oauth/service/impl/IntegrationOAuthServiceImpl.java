package com.hyrrapp.modules.integration.oauth.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationWizardSession;
import com.hyrrapp.modules.integration.exception.IntegrationException;
import com.hyrrapp.modules.integration.model.*;
import com.hyrrapp.modules.integration.oauth.client.OAuthTokenExchangeClient;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfig;
import com.hyrrapp.modules.integration.oauth.config.OAuthProviderConfigRegistry;
import com.hyrrapp.modules.integration.oauth.crypto.OAuthPkceHelper;
import com.hyrrapp.modules.integration.oauth.dto.*;
import com.hyrrapp.modules.integration.oauth.entity.IntegrationExternalAccount;
import com.hyrrapp.modules.integration.oauth.entity.IntegrationOAuthTransaction;
import com.hyrrapp.modules.integration.oauth.model.ExternalAccountStatus;
import com.hyrrapp.modules.integration.oauth.model.OAuthTransactionStatus;
import com.hyrrapp.modules.integration.oauth.model.RemoteRevocationStatus;
import com.hyrrapp.modules.integration.oauth.repository.IntegrationExternalAccountRepository;
import com.hyrrapp.modules.integration.oauth.repository.IntegrationOAuthTransactionRepository;
import com.hyrrapp.modules.integration.oauth.service.IntegrationOAuthService;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationWizardSessionRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.vault.dto.StoreCredentialRequest;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class IntegrationOAuthServiceImpl implements IntegrationOAuthService {

    private static final String DEFAULT_CALLBACK_URI = "https://app.hyrrapp.com/api/v1/integrations/oauth/callback";

    private final OAuthProviderConfigRegistry configRegistry;
    private final OAuthPkceHelper pkceHelper;
    private final OAuthTokenExchangeClient tokenClient;
    private final IntegrationOAuthTransactionRepository transactionRepository;
    private final IntegrationExternalAccountRepository externalAccountRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationWizardSessionRepository wizardSessionRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final IntegrationCredentialVaultService vaultService;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final SuperAdminAuditLogService superAdminAuditLogService;

    public IntegrationOAuthServiceImpl(OAuthProviderConfigRegistry configRegistry,
                                       OAuthPkceHelper pkceHelper,
                                       OAuthTokenExchangeClient tokenClient,
                                       IntegrationOAuthTransactionRepository transactionRepository,
                                       IntegrationExternalAccountRepository externalAccountRepository,
                                       IntegrationInstanceRepository instanceRepository,
                                       IntegrationWizardSessionRepository wizardSessionRepository,
                                       IntegrationAuthorizationService authorizationService,
                                       IntegrationCredentialVaultService vaultService,
                                       IntegrationActivityLogRepository activityLogRepository,
                                       SuperAdminAuditLogService superAdminAuditLogService) {
        this.configRegistry = configRegistry;
        this.pkceHelper = pkceHelper;
        this.tokenClient = tokenClient;
        this.transactionRepository = transactionRepository;
        this.externalAccountRepository = externalAccountRepository;
        this.instanceRepository = instanceRepository;
        this.wizardSessionRepository = wizardSessionRepository;
        this.authorizationService = authorizationService;
        this.vaultService = vaultService;
        this.activityLogRepository = activityLogRepository;
        this.superAdminAuditLogService = superAdminAuditLogService;
    }

    @Override
    @Transactional
    public OAuthInitiateResponse initiateAuthorization(UserPrincipal principal, OAuthInitiateRequest request) {
        if (principal == null) {
            throw new AccessDeniedException("User must be authenticated to initiate OAuth authorization");
        }
        if (request == null || request.getProviderId() == null || request.getProviderId().isBlank()) {
            throw new BadRequestException("providerId is required");
        }

        OAuthProviderConfig providerConfig = configRegistry.getRequiredProviderConfig(request.getProviderId());
        if (!providerConfig.isActive()) {
            throw new IntegrationException("OAuth provider is currently disabled: " + request.getProviderId(), "PROVIDER_DISABLED");
        }

        // Resolve scope and tenant context
        IntegrationScope targetScope = request.getScope() != null ? request.getScope() : IntegrationScope.COMPANY;
        Long targetCompanyId = request.getCompanyId();
        Long instanceId = request.getInstanceId();
        String wizardSessionId = request.getWizardSessionId();

        if (instanceId != null) {
            IntegrationInstance instance = instanceRepository.findById(instanceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));
            targetScope = instance.getScope();
            targetCompanyId = instance.getCompanyId();

            if (!authorizationService.hasCapability(principal, IntegrationCapability.INITIATE_AUTH, targetScope, targetCompanyId)) {
                throw new AccessDeniedException("You do not have permission to initiate authorization for this integration instance");
            }
        } else if (wizardSessionId != null) {
            IntegrationWizardSession session = wizardSessionRepository.findBySessionId(wizardSessionId)
                    .orElseThrow(() -> new ResourceNotFoundException("Wizard session not found: " + wizardSessionId));
            boolean isPlatformAdmin = principal.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN || principal.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN;
            if (!session.getUserId().equals(principal.getId()) && !isPlatformAdmin) {
                throw new AccessDeniedException("Unauthorized wizard session access");
            }
            if (session.getScope() != null) {
                targetScope = session.getScope();
            }
            targetCompanyId = session.getCompanyId();
        } else {
            if (targetScope == IntegrationScope.COMPANY && targetCompanyId == null) {
                targetCompanyId = authorizationService.resolvePrimaryCompanyId(principal);
            }
            if (!authorizationService.hasCapability(principal, IntegrationCapability.INITIATE_AUTH, targetScope, targetCompanyId)) {
                throw new AccessDeniedException("You do not have permission to initiate OAuth authorization in this scope");
            }
        }

        // Validate redirect URI against safe server allowlist to strictly prevent open redirects
        String redirectUri = DEFAULT_CALLBACK_URI;
        if (request.getRedirectUri() != null && !request.getRedirectUri().isBlank()) {
            if (!configRegistry.isValidRedirectUri(request.getRedirectUri())) {
                throw new BadRequestException("Untrusted or invalid redirect URI provided");
            }
            redirectUri = request.getRedirectUri().trim();
        }

        // Compute requested scopes
        Set<String> scopesSet = new LinkedHashSet<>(providerConfig.getDefaultScopes());
        if (request.getCustomScopes() != null) {
            scopesSet.addAll(request.getCustomScopes());
        }
        scopesSet.addAll(providerConfig.getRequiredScopes());
        String scopeParam = String.join(" ", scopesSet);

        // Generate cryptographic state & PKCE parameters
        String state = pkceHelper.generateState();
        String codeVerifier = null;
        String codeChallenge = null;
        if (providerConfig.isSupportsPkce()) {
            codeVerifier = pkceHelper.generateCodeVerifier();
            codeChallenge = pkceHelper.generateCodeChallenge(codeVerifier);
        }

        String nonce = null;
        if (providerConfig.isSupportsOidc()) {
            nonce = pkceHelper.generateNonce();
        }

        String transactionId = UUID.randomUUID().toString();
        IntegrationOAuthTransaction transaction = IntegrationOAuthTransaction.builder()
                .transactionId(transactionId)
                .state(state)
                .instanceId(instanceId)
                .wizardSessionId(wizardSessionId)
                .providerId(providerConfig.getProviderId())
                .scope(targetScope)
                .companyId(targetCompanyId)
                .userId(principal.getId())
                .codeVerifier(codeVerifier)
                .nonce(nonce)
                .redirectUri(redirectUri)
                .requestedScopes(scopeParam)
                .status(OAuthTransactionStatus.INITIATED)
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .build();

        transactionRepository.save(transaction);

        // Build authorization URL
        StringBuilder authUrl = new StringBuilder(providerConfig.getAuthorizationEndpoint());
        authUrl.append("?response_type=code")
                .append("&client_id=").append(URLEncoder.encode(providerConfig.getClientId(), StandardCharsets.UTF_8))
                .append("&redirect_uri=").append(URLEncoder.encode(redirectUri, StandardCharsets.UTF_8))
                .append("&scope=").append(URLEncoder.encode(scopeParam, StandardCharsets.UTF_8))
                .append("&state=").append(URLEncoder.encode(state, StandardCharsets.UTF_8));

        if (codeChallenge != null) {
            authUrl.append("&code_challenge=").append(URLEncoder.encode(codeChallenge, StandardCharsets.UTF_8))
                    .append("&code_challenge_method=S256");
        }

        if (nonce != null) {
            authUrl.append("&nonce=").append(URLEncoder.encode(nonce, StandardCharsets.UTF_8));
        }

        log.info("Initiated OAuth authorization for provider={} user={} state={}",
                providerConfig.getProviderId(), principal.getUsername(), state);

        return OAuthInitiateResponse.builder()
                .transactionId(transactionId)
                .authorizationUrl(authUrl.toString())
                .providerId(providerConfig.getProviderId())
                .state(state)
                .expiresAt(transaction.getExpiresAt())
                .build();
    }

    @Override
    @Transactional
    public ExternalAccountDto handleCallback(OAuthCallbackRequest request) {
        if (request == null || request.getState() == null || request.getState().isBlank()) {
            throw new BadRequestException("OAuth callback requires a valid 'state' parameter");
        }

        IntegrationOAuthTransaction transaction = transactionRepository.findByState(request.getState())
                .orElseThrow(() -> new IntegrationException("Invalid or unknown OAuth transaction state", "OAUTH_INVALID_STATE"));

        if (transaction.isExpired()) {
            transaction.setStatus(OAuthTransactionStatus.EXPIRED);
            transactionRepository.save(transaction);
            throw new IntegrationException("OAuth authorization transaction has expired", "OAUTH_TRANSACTION_EXPIRED");
        }

        if (transaction.getStatus() != OAuthTransactionStatus.INITIATED) {
            throw new IntegrationException("OAuth authorization transaction has already been consumed or cancelled", "OAUTH_TRANSACTION_ALREADY_CONSUMED");
        }

        // Check for provider-reported error response (e.g., access_denied)
        if (request.getError() != null && !request.getError().isBlank()) {
            String errorMsg = request.getErrorDescription() != null ? request.getErrorDescription() : request.getError();
            transaction.setStatus(OAuthTransactionStatus.FAILED);
            transaction.setErrorMessage(errorMsg);
            transaction.setConsumedAt(LocalDateTime.now());
            transactionRepository.save(transaction);

            log.warn("OAuth provider returned error: provider={} error={}", transaction.getProviderId(), errorMsg);
            throw new IntegrationException("OAuth provider returned error: " + errorMsg, "OAUTH_PROVIDER_DENIED");
        }

        if (request.getCode() == null || request.getCode().isBlank()) {
            transaction.setStatus(OAuthTransactionStatus.FAILED);
            transaction.setErrorMessage("Authorization code missing from callback");
            transactionRepository.save(transaction);
            throw new BadRequestException("Authorization code is missing from callback");
        }

        OAuthProviderConfig providerConfig = configRegistry.getRequiredProviderConfig(transaction.getProviderId());

        // 1. Exchange authorization code for tokens
        Map<String, Object> tokenResponse = tokenClient.exchangeAuthorizationCode(
                providerConfig,
                request.getCode(),
                transaction.getRedirectUri(),
                transaction.getCodeVerifier()
        );

        String accessToken = (String) tokenResponse.get("access_token");
        if (accessToken == null || accessToken.isBlank()) {
            transaction.setStatus(OAuthTransactionStatus.FAILED);
            transaction.setErrorMessage("Provider response did not contain access_token");
            transactionRepository.save(transaction);
            throw new IntegrationException("Provider did not return an access_token", "OAUTH_MISSING_TOKEN");
        }

        String refreshToken = (String) tokenResponse.get("refresh_token");
        String tokenType = (String) tokenResponse.getOrDefault("token_type", "Bearer");
        String grantedScope = (String) tokenResponse.getOrDefault("scope", transaction.getRequestedScopes());
        String idToken = (String) tokenResponse.get("id_token");

        Long expiresIn = null;
        if (tokenResponse.get("expires_in") != null) {
            try {
                expiresIn = Long.parseLong(String.valueOf(tokenResponse.get("expires_in")));
            } catch (NumberFormatException ignored) {}
        }
        LocalDateTime tokenExpiresAt = (expiresIn != null) ? LocalDateTime.now().plusSeconds(expiresIn) : null;

        // 2. Identity Assertion and Account Resolution
        String externalAccountId = null;
        String displayName = null;
        String email = null;

        // Try OIDC ID token first
        if (idToken != null && providerConfig.isSupportsOidc()) {
            Map<String, Object> idClaims = tokenClient.parseOidcIdTokenPayload(idToken);
            if (!idClaims.isEmpty()) {
                externalAccountId = (String) idClaims.get("sub");
                email = (String) idClaims.get("email");
                displayName = (String) idClaims.getOrDefault("name", email);
            }
        }

        // If not resolved from ID token, fetch userinfo from provider endpoint
        if (externalAccountId == null) {
            Map<String, Object> userInfo = tokenClient.fetchUserInfo(providerConfig, accessToken);
            if (!userInfo.isEmpty()) {
                externalAccountId = String.valueOf(userInfo.getOrDefault("id", userInfo.getOrDefault("sub", userInfo.get("user_id"))));
                displayName = (String) userInfo.getOrDefault("name", userInfo.getOrDefault("login", userInfo.get("display_name")));
                email = (String) userInfo.get("email");
            }
        }

        if (externalAccountId == null || "null".equals(externalAccountId)) {
            externalAccountId = "ext-" + UUID.randomUUID().toString().substring(0, 12);
        }
        if (displayName == null) {
            displayName = providerConfig.getName() + " Account (" + externalAccountId + ")";
        }

        // 3. Resolve or Create Target IntegrationInstance
        IntegrationInstance instance = resolveOrCreateInstance(transaction, providerConfig, displayName);

        // 4. Secure Credential Vault Storage (Module 09)
        Map<String, String> credentialsMap = new LinkedHashMap<>();
        credentialsMap.put("accessToken", accessToken);
        if (refreshToken != null) {
            credentialsMap.put("refreshToken", refreshToken);
        }
        credentialsMap.put("tokenType", tokenType);
        credentialsMap.put("grantedScopes", grantedScope);
        if (idToken != null) {
            credentialsMap.put("idToken", idToken);
        }

        vaultService.storeCredential(
                null,
                instance.getId(),
                StoreCredentialRequest.builder()
                        .credentialType(CredentialType.OAUTH2_TOKENS)
                        .credentials(credentialsMap)
                        .expiresAt(tokenExpiresAt)
                        .build()
        );

        // 5. Create or Update External Account Link
        IntegrationExternalAccount account = externalAccountRepository.findByInstanceId(instance.getId())
                .orElseGet(() -> IntegrationExternalAccount.builder()
                        .instanceId(instance.getId())
                        .providerId(providerConfig.getProviderId())
                        .build());

        account.setExternalAccountId(externalAccountId);
        account.setDisplayName(displayName);
        account.setEmail(email);
        account.setGrantedScopes(grantedScope);
        account.setStatus(ExternalAccountStatus.CONNECTED);
        account.setLastAuthorizedAt(LocalDateTime.now());
        account.setTokenExpiresAt(tokenExpiresAt);
        account.setRemoteRevocationStatus(
                providerConfig.getRevocationEndpoint() != null ? RemoteRevocationStatus.PENDING : RemoteRevocationStatus.NOT_SUPPORTED
        );

        IntegrationExternalAccount savedAccount = externalAccountRepository.save(account);

        // 6. Update Instance Lifecycle State
        instance.setStatus(IntegrationLifecycleState.CONNECTED);
        instance.setHealthStatus(IntegrationHealthStatus.HEALTHY);
        instance.setLastValidatedAt(LocalDateTime.now());
        instance.setLastValidationStatus("VALIDATED");
        instance.setStatusMessage("Connected via OAuth 2.0 to " + displayName);
        instanceRepository.save(instance);

        // 7. Update Wizard Session if applicable
        if (transaction.getWizardSessionId() != null) {
            wizardSessionRepository.findBySessionId(transaction.getWizardSessionId()).ifPresent(session -> {
                session.setAuthorizationStatus(WizardAuthorizationStatus.AUTHORIZED);
                session.setValidationStatus(WizardValidationStatus.VALIDATED);
                session.setCompletedInstanceId(instance.getId());
                session.setCurrentStage(WizardStage.REVIEW_CONFIRM);
                wizardSessionRepository.save(session);
            });
        }

        // 8. Mark Transaction Consumed
        transaction.setStatus(OAuthTransactionStatus.EXCHANGED);
        transaction.setConsumedAt(LocalDateTime.now());
        transactionRepository.save(transaction);

        // 9. Audit Logging
        recordActivityLog(instance, IntegrationActivityType.STATUS_CHANGED, "Connected external account '" + displayName + "' (id=" + externalAccountId + ")");
        try {
            superAdminAuditLogService.logAction(
                    1L,
                    "system@hyrrapp.com",
                    instance.getId(),
                    instance.getName(),
                    "OAUTH_ACCOUNT_CONNECTED",
                    "Connected OAuth account " + displayName + " for provider " + providerConfig.getProviderId()
            );
        } catch (Exception e) {
            log.warn("Failed to record audit log: {}", e.getMessage());
        }

        log.info("Successfully completed OAuth authorization: provider={} instanceId={} account={}",
                providerConfig.getProviderId(), instance.getId(), displayName);

        return toDto(savedAccount);
    }

    @Override
    @Transactional
    public ExternalAccountDto refreshTokens(UserPrincipal principal, Long instanceId) {
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.CONNECT_ACCOUNT);

        IntegrationExternalAccount account = externalAccountRepository.findByInstanceId(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("External account not found for instance: " + instanceId));

        if (account.getStatus() == ExternalAccountStatus.DISCONNECTED || account.getStatus() == ExternalAccountStatus.REVOKED) {
            throw new IntegrationException("Cannot refresh tokens for disconnected external account", "OAUTH_ACCOUNT_DISCONNECTED");
        }

        OAuthProviderConfig providerConfig = configRegistry.getRequiredProviderConfig(account.getProviderId());
        Map<String, String> credentials = vaultService.getInternalDecryptedCredentials(instanceId);
        String refreshToken = credentials.get("refreshToken");

        if (refreshToken == null || refreshToken.isBlank()) {
            account.setStatus(ExternalAccountStatus.REAUTHORIZATION_REQUIRED);
            externalAccountRepository.save(account);
            throw new IntegrationException("Refresh token is unavailable. Reauthorization is required.", "OAUTH_REAUTHORIZATION_REQUIRED");
        }

        // Perform refresh request
        Map<String, Object> refreshResponse = tokenClient.refreshAccessToken(providerConfig, refreshToken);

        String newAccessToken = (String) refreshResponse.get("access_token");
        String rotatedRefreshToken = (String) refreshResponse.getOrDefault("refresh_token", refreshToken);

        Long expiresIn = null;
        if (refreshResponse.get("expires_in") != null) {
            try {
                expiresIn = Long.parseLong(String.valueOf(refreshResponse.get("expires_in")));
            } catch (NumberFormatException ignored) {}
        }
        LocalDateTime tokenExpiresAt = (expiresIn != null) ? LocalDateTime.now().plusSeconds(expiresIn) : null;

        // Atomically update vault
        Map<String, String> updatedCreds = new LinkedHashMap<>(credentials);
        updatedCreds.put("accessToken", newAccessToken);
        updatedCreds.put("refreshToken", rotatedRefreshToken);

        vaultService.storeCredential(
                principal,
                instanceId,
                StoreCredentialRequest.builder()
                        .credentialType(CredentialType.OAUTH2_TOKENS)
                        .credentials(updatedCreds)
                        .expiresAt(tokenExpiresAt)
                        .build()
        );

        account.setTokenExpiresAt(tokenExpiresAt);
        account.setLastRefreshAt(LocalDateTime.now());
        account.setStatus(ExternalAccountStatus.CONNECTED);
        IntegrationExternalAccount savedAccount = externalAccountRepository.save(account);

        recordActivityLog(instance, IntegrationActivityType.REAUTHORIZED, "Successfully refreshed OAuth access tokens");
        return toDto(savedAccount);
    }

    @Override
    @Transactional(readOnly = true)
    public ExternalAccountDto getExternalAccount(UserPrincipal principal, Long instanceId) {
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.VIEW_DETAILS);
        IntegrationExternalAccount account = externalAccountRepository.findByInstanceId(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("No external account connection found for instance: " + instanceId));
        return toDto(account);
    }

    @Override
    @Transactional
    public OAuthDisconnectionResponse disconnectExternalAccount(UserPrincipal principal, Long instanceId, String reason) {
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.DISCONNECT);

        IntegrationExternalAccount account = externalAccountRepository.findByInstanceId(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("External account connection not found for instance: " + instanceId));

        OAuthProviderConfig providerConfig = configRegistry.getRequiredProviderConfig(account.getProviderId());

        // 1. Attempt remote revocation if supported
        RemoteRevocationStatus remoteStatus = RemoteRevocationStatus.NOT_SUPPORTED;
        if (providerConfig.getRevocationEndpoint() != null) {
            try {
                Map<String, String> creds = vaultService.getInternalDecryptedCredentials(instanceId);
                String token = creds.getOrDefault("accessToken", creds.get("refreshToken"));
                if (token != null) {
                    boolean success = tokenClient.revokeToken(providerConfig, token);
                    remoteStatus = success ? RemoteRevocationStatus.CONFIRMED : RemoteRevocationStatus.FAILED;
                }
            } catch (Exception e) {
                log.warn("Remote token revocation failed for instance {}: {}", instanceId, e.getMessage());
                remoteStatus = RemoteRevocationStatus.FAILED;
            }
        }

        // 2. Local disconnection
        account.setStatus(ExternalAccountStatus.DISCONNECTED);
        account.setDisconnectedAt(LocalDateTime.now());
        account.setDisconnectionReason(reason != null ? reason : "Disconnected by authorized user");
        account.setRemoteRevocationStatus(remoteStatus);
        externalAccountRepository.save(account);

        // 3. Revoke Vault Credentials
        vaultService.revokeCredential(principal, instanceId, "External account disconnected");

        // 4. Update Instance Status
        instance.setStatus(IntegrationLifecycleState.DISCONNECTED);
        instance.setHealthStatus(IntegrationHealthStatus.DEGRADED);
        instance.setStatusMessage("Disconnected: " + account.getDisconnectionReason());
        instanceRepository.save(instance);

        recordActivityLog(instance, IntegrationActivityType.DISCONNECTED, "Disconnected account '" + account.getDisplayName() + "' (remoteRevocation=" + remoteStatus + ")");
        try {
            superAdminAuditLogService.logAction(
                    principal != null ? principal.getId() : 1L,
                    principal != null ? principal.getUsername() : "system@hyrrapp.com",
                    instance.getId(),
                    instance.getName(),
                    "OAUTH_DISCONNECTED",
                    "Disconnected OAuth account " + account.getDisplayName()
            );
        } catch (Exception e) {
            log.warn("Failed to record audit log: {}", e.getMessage());
        }

        return OAuthDisconnectionResponse.builder()
                .instanceId(instanceId)
                .providerId(account.getProviderId())
                .status(ExternalAccountStatus.DISCONNECTED)
                .remoteRevocationStatus(remoteStatus)
                .message("External account disconnected successfully")
                .build();
    }

    @Override
    @Transactional
    public OAuthInitiateResponse reauthorize(UserPrincipal principal, Long instanceId) {
        IntegrationInstance instance = getAuthorizedInstance(principal, instanceId, IntegrationCapability.INITIATE_AUTH);

        OAuthInitiateRequest initReq = OAuthInitiateRequest.builder()
                .instanceId(instanceId)
                .providerId(instance.getProviderId())
                .scope(instance.getScope())
                .companyId(instance.getCompanyId())
                .build();

        return initiateAuthorization(principal, initReq);
    }

    private IntegrationInstance resolveOrCreateInstance(IntegrationOAuthTransaction transaction,
                                                         OAuthProviderConfig providerConfig,
                                                         String displayName) {
        if (transaction.getInstanceId() != null) {
            return instanceRepository.findById(transaction.getInstanceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + transaction.getInstanceId()));
        }

        // Check if wizard session has completedInstanceId
        if (transaction.getWizardSessionId() != null) {
            Optional<IntegrationWizardSession> optWiz = wizardSessionRepository.findBySessionId(transaction.getWizardSessionId());
            if (optWiz.isPresent() && optWiz.get().getCompletedInstanceId() != null) {
                return instanceRepository.findById(optWiz.get().getCompletedInstanceId())
                        .orElseThrow(() -> new ResourceNotFoundException("Completed instance not found"));
            }
        }

        // Create new instance
        String instanceKey = "inst-" + providerConfig.getProviderId() + "-" + UUID.randomUUID().toString().substring(0, 8);
        IntegrationInstance newInst = IntegrationInstance.builder()
                .instanceKey(instanceKey)
                .providerId(providerConfig.getProviderId())
                .name(providerConfig.getName() + " (" + displayName + ")")
                .scope(transaction.getScope())
                .companyId(transaction.getCompanyId())
                .userId(transaction.getScope() == IntegrationScope.PERSONAL_USER ? transaction.getUserId() : null)
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .createdBy("OAuth Flow")
                .updatedBy("OAuth Flow")
                .build();

        return instanceRepository.save(newInst);
    }

    private IntegrationInstance getAuthorizedInstance(UserPrincipal principal, Long instanceId, IntegrationCapability capability) {
        IntegrationInstance instance = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + instanceId));

        if (!authorizationService.hasCapability(principal, capability, instance.getScope(), instance.getCompanyId())) {
            throw new AccessDeniedException("You do not have permission to perform " + capability + " on this integration instance");
        }

        return instance;
    }

    private ExternalAccountDto toDto(IntegrationExternalAccount account) {
        return ExternalAccountDto.builder()
                .instanceId(account.getInstanceId())
                .providerId(account.getProviderId())
                .externalAccountId(account.getExternalAccountId())
                .displayName(account.getDisplayName())
                .email(account.getEmail())
                .grantedScopes(account.getGrantedScopes())
                .status(account.getStatus())
                .connectedAt(account.getConnectedAt())
                .lastAuthorizedAt(account.getLastAuthorizedAt())
                .tokenExpiresAt(account.getTokenExpiresAt())
                .lastRefreshAt(account.getLastRefreshAt())
                .remoteRevocationStatus(account.getRemoteRevocationStatus())
                .build();
    }

    private void recordActivityLog(IntegrationInstance instance, IntegrationActivityType eventType, String details) {
        try {
            IntegrationActivityLog logEntry = IntegrationActivityLog.builder()
                    .instanceId(instance.getId())
                    .providerId(instance.getProviderId())
                    .eventType(eventType)
                    .previousStatus(instance.getStatus())
                    .newStatus(instance.getStatus())
                    .performedBy("OAuth Engine")
                    .userRole("SYSTEM")
                    .scope(instance.getScope())
                    .details(details)
                    .build();
            activityLogRepository.save(logEntry);
        } catch (Exception e) {
            log.warn("Failed to record activity log: {}", e.getMessage());
        }
    }
}
