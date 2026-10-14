package com.hyrrapp.modules.integration.oauth;

import com.hyrrapp.modules.integration.exception.IntegrationException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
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
import com.hyrrapp.modules.integration.oauth.service.impl.IntegrationOAuthServiceImpl;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationWizardSessionRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.vault.dto.CredentialMetadataDto;
import com.hyrrapp.modules.integration.vault.model.CredentialStatus;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationOAuthServiceTest {

    @Mock
    private OAuthTokenExchangeClient tokenClient;

    @Mock
    private IntegrationOAuthTransactionRepository transactionRepository;

    @Mock
    private IntegrationExternalAccountRepository externalAccountRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationWizardSessionRepository wizardSessionRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private IntegrationCredentialVaultService vaultService;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    private OAuthProviderConfigRegistry configRegistry;
    private OAuthPkceHelper pkceHelper;
    private IntegrationOAuthServiceImpl oauthService;
    private UserPrincipal adminPrincipal;
    private IntegrationInstance testInstance;

    @BeforeEach
    void setUp() {
        configRegistry = new OAuthProviderConfigRegistry(new MockEnvironment());
        configRegistry.init();
        pkceHelper = new OAuthPkceHelper();

        oauthService = new IntegrationOAuthServiceImpl(
                configRegistry,
                pkceHelper,
                tokenClient,
                transactionRepository,
                externalAccountRepository,
                instanceRepository,
                wizardSessionRepository,
                authorizationService,
                vaultService,
                activityLogRepository,
                superAdminAuditLogService
        );

        User admin = User.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();
        adminPrincipal = UserPrincipal.create(admin);

        testInstance = IntegrationInstance.builder()
                .id(10L)
                .instanceKey("inst-test-10")
                .providerId("github")
                .name("GitHub Test")
                .scope(IntegrationScope.COMPANY)
                .companyId(100L)
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .build();
    }

    @Test
    @DisplayName("initiateAuthorization should create transaction, generate PKCE challenge, and return valid URL")
    void testInitiateAuthorizationSuccess() {
        when(instanceRepository.findById(10L)).thenReturn(Optional.of(testInstance));
        when(authorizationService.hasCapability(any(), eq(IntegrationCapability.INITIATE_AUTH), eq(IntegrationScope.COMPANY), eq(100L)))
                .thenReturn(true);
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        OAuthInitiateRequest req = OAuthInitiateRequest.builder()
                .instanceId(10L)
                .providerId("github")
                .build();

        OAuthInitiateResponse response = oauthService.initiateAuthorization(adminPrincipal, req);

        assertThat(response).isNotNull();
        assertThat(response.getState()).isNotBlank();
        assertThat(response.getAuthorizationUrl()).contains("https://github.com/login/oauth/authorize");
        assertThat(response.getAuthorizationUrl()).contains("code_challenge=");
        assertThat(response.getAuthorizationUrl()).contains("code_challenge_method=S256");

        ArgumentCaptor<IntegrationOAuthTransaction> txCaptor = ArgumentCaptor.forClass(IntegrationOAuthTransaction.class);
        verify(transactionRepository).save(txCaptor.capture());
        IntegrationOAuthTransaction savedTx = txCaptor.getValue();
        assertThat(savedTx.getStatus()).isEqualTo(OAuthTransactionStatus.INITIATED);
        assertThat(savedTx.getCodeVerifier()).isNotBlank();
    }

    @Test
    @DisplayName("handleCallback should exchange code, store tokens in Module 09 vault, and connect account")
    void testHandleCallbackSuccess() {
        String state = "test-state-nonce-12345";
        IntegrationOAuthTransaction tx = IntegrationOAuthTransaction.builder()
                .id(1L)
                .transactionId(UUID.randomUUID().toString())
                .state(state)
                .instanceId(10L)
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(100L)
                .userId(1L)
                .codeVerifier("test-verifier")
                .redirectUri("https://app.hyrrapp.com/api/v1/integrations/oauth/callback")
                .requestedScopes("read:user repo")
                .status(OAuthTransactionStatus.INITIATED)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(transactionRepository.findByState(state)).thenReturn(Optional.of(tx));
        when(instanceRepository.findById(10L)).thenReturn(Optional.of(testInstance));

        Map<String, Object> tokenResponse = Map.of(
                "access_token", "gho_secret_access_token_xyz",
                "token_type", "bearer",
                "scope", "read:user,repo"
        );
        when(tokenClient.exchangeAuthorizationCode(any(), eq("auth-code-123"), any(), eq("test-verifier")))
                .thenReturn(tokenResponse);

        Map<String, Object> userInfo = Map.of(
                "id", 98765,
                "login", "octocat-dev",
                "email", "octocat@github.com"
        );
        when(tokenClient.fetchUserInfo(any(), eq("gho_secret_access_token_xyz"))).thenReturn(userInfo);

        when(externalAccountRepository.findByInstanceId(10L)).thenReturn(Optional.empty());
        when(externalAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        OAuthCallbackRequest callbackReq = OAuthCallbackRequest.builder()
                .state(state)
                .code("auth-code-123")
                .build();

        ExternalAccountDto result = oauthService.handleCallback(callbackReq);

        assertThat(result).isNotNull();
        assertThat(result.getDisplayName()).isEqualTo("octocat-dev");
        assertThat(result.getEmail()).isEqualTo("octocat@github.com");
        assertThat(result.getStatus()).isEqualTo(ExternalAccountStatus.CONNECTED);

        // Security check: Tokens must be stored in Module 09 Credential Vault!
        verify(vaultService).storeCredential(isNull(), eq(10L), any());
        assertThat(testInstance.getStatus()).isEqualTo(IntegrationLifecycleState.CONNECTED);
        assertThat(tx.getStatus()).isEqualTo(OAuthTransactionStatus.EXCHANGED);
    }

    @Test
    @DisplayName("handleCallback should reject replayed or already consumed transaction")
    void testReplayedTransactionRejected() {
        String state = "consumed-state";
        IntegrationOAuthTransaction tx = IntegrationOAuthTransaction.builder()
                .state(state)
                .status(OAuthTransactionStatus.EXCHANGED) // Already consumed
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(transactionRepository.findByState(state)).thenReturn(Optional.of(tx));

        OAuthCallbackRequest req = OAuthCallbackRequest.builder()
                .state(state)
                .code("any-code")
                .build();

        assertThatThrownBy(() -> oauthService.handleCallback(req))
                .isInstanceOf(IntegrationException.class)
                .hasMessageContaining("already been consumed");
    }

    @Test
    @DisplayName("handleCallback should reject expired transaction")
    void testExpiredTransactionRejected() {
        String state = "expired-state";
        IntegrationOAuthTransaction tx = IntegrationOAuthTransaction.builder()
                .state(state)
                .status(OAuthTransactionStatus.INITIATED)
                .expiresAt(LocalDateTime.now().minusMinutes(1)) // Expired
                .build();

        when(transactionRepository.findByState(state)).thenReturn(Optional.of(tx));

        OAuthCallbackRequest req = OAuthCallbackRequest.builder()
                .state(state)
                .code("any-code")
                .build();

        assertThatThrownBy(() -> oauthService.handleCallback(req))
                .isInstanceOf(IntegrationException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("handleCallback should process provider-reported error cleanly")
    void testProviderReportedErrorHandled() {
        String state = "denied-state";
        IntegrationOAuthTransaction tx = IntegrationOAuthTransaction.builder()
                .state(state)
                .providerId("github")
                .status(OAuthTransactionStatus.INITIATED)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();

        when(transactionRepository.findByState(state)).thenReturn(Optional.of(tx));

        OAuthCallbackRequest req = OAuthCallbackRequest.builder()
                .state(state)
                .error("access_denied")
                .errorDescription("User cancelled consent")
                .build();

        assertThatThrownBy(() -> oauthService.handleCallback(req))
                .isInstanceOf(IntegrationException.class)
                .hasMessageContaining("User cancelled consent");

        assertThat(tx.getStatus()).isEqualTo(OAuthTransactionStatus.FAILED);
    }

    @Test
    @DisplayName("refreshTokens should retrieve refresh token from vault, update credentials, and refresh account")
    void testRefreshTokensSuccess() {
        when(instanceRepository.findById(10L)).thenReturn(Optional.of(testInstance));
        when(authorizationService.hasCapability(any(), eq(IntegrationCapability.CONNECT_ACCOUNT), eq(IntegrationScope.COMPANY), eq(100L)))
                .thenReturn(true);

        IntegrationExternalAccount account = IntegrationExternalAccount.builder()
                .instanceId(10L)
                .providerId("microsoft-teams")
                .externalAccountId("user-ms-123")
                .displayName("MS User")
                .status(ExternalAccountStatus.CONNECTED)
                .build();
        when(externalAccountRepository.findByInstanceId(10L)).thenReturn(Optional.of(account));
        when(externalAccountRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        when(vaultService.getInternalDecryptedCredentials(10L))
                .thenReturn(Map.of("accessToken", "old-token", "refreshToken", "valid-refresh-token"));

        when(tokenClient.refreshAccessToken(any(), eq("valid-refresh-token")))
                .thenReturn(Map.of("access_token", "new-token", "refresh_token", "new-rotated-refresh-token", "expires_in", 3600));

        ExternalAccountDto refreshed = oauthService.refreshTokens(adminPrincipal, 10L);

        assertThat(refreshed).isNotNull();
        assertThat(refreshed.getStatus()).isEqualTo(ExternalAccountStatus.CONNECTED);
        verify(vaultService).storeCredential(eq(adminPrincipal), eq(10L), any());
    }

    @Test
    @DisplayName("disconnectExternalAccount should invoke remote revocation, revoke vault secrets, and disconnect instance")
    void testDisconnectExternalAccountSuccess() {
        when(instanceRepository.findById(10L)).thenReturn(Optional.of(testInstance));
        when(authorizationService.hasCapability(any(), eq(IntegrationCapability.DISCONNECT), eq(IntegrationScope.COMPANY), eq(100L)))
                .thenReturn(true);

        IntegrationExternalAccount account = IntegrationExternalAccount.builder()
                .instanceId(10L)
                .providerId("slack")
                .displayName("Slack Workspace")
                .status(ExternalAccountStatus.CONNECTED)
                .build();
        when(externalAccountRepository.findByInstanceId(10L)).thenReturn(Optional.of(account));

        when(vaultService.getInternalDecryptedCredentials(10L))
                .thenReturn(Map.of("accessToken", "xoxp-user-token"));
        when(tokenClient.revokeToken(any(), eq("xoxp-user-token"))).thenReturn(true);

        OAuthDisconnectionResponse res = oauthService.disconnectExternalAccount(adminPrincipal, 10L, "User requested");

        assertThat(res).isNotNull();
        assertThat(res.getStatus()).isEqualTo(ExternalAccountStatus.DISCONNECTED);
        assertThat(res.getRemoteRevocationStatus()).isEqualTo(RemoteRevocationStatus.CONFIRMED);
        verify(vaultService).revokeCredential(eq(adminPrincipal), eq(10L), anyString());
        assertThat(testInstance.getStatus()).isEqualTo(IntegrationLifecycleState.DISCONNECTED);
    }
}
