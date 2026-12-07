package com.hyrrapp.modules.integration.apikey;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.crypto.ApiKeyGenerator;
import com.hyrrapp.modules.integration.apikey.dto.*;
import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.apikey.repository.PlatformApiKeyRepository;
import com.hyrrapp.modules.integration.apikey.service.impl.PlatformApiKeyServiceImpl;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformApiKeyServiceTest {

    @Mock
    private PlatformApiKeyRepository apiKeyRepository;

    @Spy
    private ApiKeyGenerator apiKeyGenerator = new ApiKeyGenerator();

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @InjectMocks
    private PlatformApiKeyServiceImpl apiKeyService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal userPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();

        userPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("user@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .build();
    }

    @Test
    @DisplayName("Admin can create a PLATFORM scoped key with PLATFORM_ADMIN scope")
    void testCreatePlatformApiKeyByAdmin() {
        CreateApiKeyRequest request = CreateApiKeyRequest.builder()
                .name("Global Admin Key")
                .ownershipScope(IntegrationScope.PLATFORM)
                .scopes(Set.of(ApiKeyScopePermission.PLATFORM_ADMIN, ApiKeyScopePermission.READ_JOBS))
                .environment("live")
                .build();

        when(apiKeyRepository.save(any(PlatformApiKey.class))).thenAnswer(inv -> {
            PlatformApiKey k = inv.getArgument(0);
            k.setId(10L);
            return k;
        });

        CreateApiKeyResponse response = apiKeyService.createApiKey(adminPrincipal, request);

        assertThat(response).isNotNull();
        assertThat(response.getRawApiKey()).startsWith("hyrr_live_");
        assertThat(response.getMetadata().getName()).isEqualTo("Global Admin Key");
        assertThat(response.getMetadata().getOwnershipScope()).isEqualTo(IntegrationScope.PLATFORM);
        verify(apiKeyRepository).save(any(PlatformApiKey.class));
        verify(activityLogRepository).save(any());
    }

    @Test
    @DisplayName("Non-admin user cannot create a PLATFORM scoped key")
    void testCreatePlatformKeyByNonAdminThrowsAccessDenied() {
        CreateApiKeyRequest request = CreateApiKeyRequest.builder()
                .name("Unauthorized Platform Key")
                .ownershipScope(IntegrationScope.PLATFORM)
                .scopes(Set.of(ApiKeyScopePermission.READ_JOBS))
                .build();

        assertThatThrownBy(() -> apiKeyService.createApiKey(userPrincipal, request))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Non-admin user cannot grant PLATFORM_ADMIN scope to a key")
    void testCreateKeyWithPlatformAdminScopeByNonAdminThrows() {
        when(authorizationService.hasCapability(any(), eq(IntegrationCapability.MANAGE_CREDENTIALS), eq(IntegrationScope.PERSONAL_USER), any()))
                .thenReturn(true);

        CreateApiKeyRequest request = CreateApiKeyRequest.builder()
                .name("Privilege Escalation Attempt")
                .ownershipScope(IntegrationScope.PERSONAL_USER)
                .scopes(Set.of(ApiKeyScopePermission.PLATFORM_ADMIN))
                .build();

        assertThatThrownBy(() -> apiKeyService.createApiKey(userPrincipal, request))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("authenticateKey returns valid key and updates lastUsedAt")
    void testAuthenticateKeySuccess() {
        ApiKeyGenerator.GeneratedApiKey gen = apiKeyGenerator.generateKey("live");

        PlatformApiKey key = PlatformApiKey.builder()
                .id(1L)
                .keyIdentifier(gen.keyIdentifier())
                .keyHash(gen.keyHash())
                .status(ApiKeyStatus.ACTIVE)
                .ownershipScope(IntegrationScope.PLATFORM)
                .ownerUserId(1L)
                .createdBy("admin")
                .build();
        key.setScopePermissions(Set.of(ApiKeyScopePermission.READ_JOBS));

        when(apiKeyRepository.findByKeyHash(gen.keyHash())).thenReturn(Optional.of(key));
        when(apiKeyRepository.save(any(PlatformApiKey.class))).thenReturn(key);

        Optional<PlatformApiKey> result = apiKeyService.authenticateKey(gen.rawApiKey());

        assertThat(result).isPresent();
        assertThat(result.get().getKeyIdentifier()).isEqualTo(gen.keyIdentifier());
        assertThat(result.get().getLastUsedAt()).isNotNull();
        verify(apiKeyRepository).save(key);
    }

    @Test
    @DisplayName("authenticateKey rejects revoked or expired key")
    void testAuthenticateKeyRevoked() {
        ApiKeyGenerator.GeneratedApiKey gen = apiKeyGenerator.generateKey("live");

        PlatformApiKey revokedKey = PlatformApiKey.builder()
                .id(1L)
                .keyIdentifier(gen.keyIdentifier())
                .keyHash(gen.keyHash())
                .status(ApiKeyStatus.REVOKED)
                .build();

        when(apiKeyRepository.findByKeyHash(gen.keyHash())).thenReturn(Optional.of(revokedKey));

        Optional<PlatformApiKey> result = apiKeyService.authenticateKey(gen.rawApiKey());
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("rotateApiKey revokes old key and returns replacement with new raw secret")
    void testRotateApiKey() {
        PlatformApiKey oldKey = PlatformApiKey.builder()
                .id(1L)
                .keyIdentifier("old-ident")
                .keyHash("old-hash")
                .name("Legacy Key")
                .ownershipScope(IntegrationScope.PLATFORM)
                .status(ApiKeyStatus.ACTIVE)
                .environment("live")
                .scopes("READ_JOBS")
                .build();

        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(oldKey));
        when(apiKeyRepository.save(any(PlatformApiKey.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateApiKeyResponse response = apiKeyService.rotateApiKey(adminPrincipal, 1L, new RotateApiKeyRequest("Scheduled rotation", null));

        assertThat(response).isNotNull();
        assertThat(response.getRawApiKey()).startsWith("hyrr_live_");
        assertThat(oldKey.getStatus()).isEqualTo(ApiKeyStatus.REVOKED);
        verify(apiKeyRepository, times(2)).save(any(PlatformApiKey.class));
    }

    @Test
    void secondaryCompanyMembershipCanReadItsKey() {
        PlatformApiKey key = companyKey(77L);
        when(apiKeyRepository.findById(10L)).thenReturn(Optional.of(key));
        when(authorizationService.canAccessScope(userPrincipal, IntegrationScope.COMPANY, 77L)).thenReturn(true);

        assertThat(apiKeyService.getApiKeyMetadata(userPrincipal, 10L).getCompanyId()).isEqualTo(77L);
        verify(authorizationService, never()).resolvePrimaryCompanyId(userPrincipal);
    }

    @Test
    void companyMemberWithoutCredentialCapabilityCannotRevokeKey() {
        PlatformApiKey key = companyKey(77L);
        when(apiKeyRepository.findById(10L)).thenReturn(Optional.of(key));
        when(authorizationService.canAccessScope(userPrincipal, IntegrationScope.COMPANY, 77L)).thenReturn(true);

        assertThatThrownBy(() -> apiKeyService.revokeApiKey(userPrincipal, 10L, new RevokeApiKeyRequest("test")))
                .isInstanceOf(AccessDeniedException.class);
        verify(authorizationService).hasCapability(userPrincipal, IntegrationCapability.MANAGE_CREDENTIALS,
                IntegrationScope.COMPANY, 77L);
        verify(apiKeyRepository, never()).save(any());
    }

    @Test
    void missingPrincipalCannotReadKeyMetadata() {
        assertThatThrownBy(() -> apiKeyService.getApiKeyMetadata(null, 10L))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(apiKeyRepository);
    }

    private PlatformApiKey companyKey(Long companyId) {
        return PlatformApiKey.builder().id(10L).keyIdentifier("test-key").name("Company key")
                .ownershipScope(IntegrationScope.COMPANY).companyId(companyId).ownerUserId(3L)
                .status(ApiKeyStatus.ACTIVE).scopes("READ_JOBS").build();
    }
}
