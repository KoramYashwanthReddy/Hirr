package com.hyrrapp.modules.integration.vault;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationCapability;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.integration.vault.crypto.impl.VaultEncryptionServiceImpl;
import com.hyrrapp.modules.integration.vault.crypto.impl.VaultKeyManagerImpl;
import com.hyrrapp.modules.integration.vault.dto.CredentialMetadataDto;
import com.hyrrapp.modules.integration.vault.dto.RotateCredentialRequest;
import com.hyrrapp.modules.integration.vault.dto.StoreCredentialRequest;
import com.hyrrapp.modules.integration.vault.entity.IntegrationCredential;
import com.hyrrapp.modules.integration.vault.model.CredentialStatus;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import com.hyrrapp.modules.integration.vault.service.impl.IntegrationCredentialVaultServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationCredentialVaultServiceTest {

    @Mock
    private IntegrationCredentialRepository credentialRepository;

    @Mock
    private IntegrationInstanceRepository instanceRepository;

    @Mock
    private IntegrationAuthorizationService authorizationService;

    @Mock
    private IntegrationActivityLogRepository activityLogRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private VaultEncryptionService encryptionService;
    private ObjectMapper objectMapper;
    private IntegrationCredentialVaultServiceImpl vaultService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal userPrincipal;
    private IntegrationInstance companyInstance;
    private IntegrationInstance personalInstance;

    @BeforeEach
    void setUp() {
        VaultKeyManagerImpl keyManager = new VaultKeyManagerImpl(
                "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970",
                "v1", null);
        keyManager.init();
        encryptionService = new VaultEncryptionServiceImpl(keyManager);
        objectMapper = new ObjectMapper();

        vaultService = new IntegrationCredentialVaultServiceImpl(
                credentialRepository,
                instanceRepository,
                authorizationService,
                activityLogRepository,
                auditLogService,
                encryptionService,
                objectMapper
        );

        User adminUser = User.builder().id(1L).email("admin@hyrrapp.com").role(Role.SUPER_ADMIN).active(true).build();
        adminPrincipal = UserPrincipal.create(adminUser);

        User regularUser = User.builder().id(2L).email("recruiter@acme.com").role(Role.RECRUITER).active(true).build();
        userPrincipal = UserPrincipal.create(regularUser);

        companyInstance = IntegrationInstance.builder()
                .id(100L)
                .instanceKey("inst-company-slack-100")
                .providerId("slack")
                .name("Acme Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(10L)
                .status(IntegrationLifecycleState.CONNECTED)
                .build();

        personalInstance = IntegrationInstance.builder()
                .id(200L)
                .instanceKey("inst-personal-gh-200")
                .providerId("github")
                .name("Personal GitHub")
                .scope(IntegrationScope.PERSONAL_USER)
                .userId(2L)
                .status(IntegrationLifecycleState.CONNECTED)
                .build();
    }

    @Test
    @DisplayName("Should successfully store encrypted credentials and return sanitized metadata")
    void testStoreCredentialSuccess() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(authorizationService.hasCapability(eq(adminPrincipal), eq(IntegrationCapability.MANAGE_CREDENTIALS), eq(IntegrationScope.COMPANY), eq(10L)))
                .thenReturn(true);
        when(credentialRepository.findByInstanceId(100L)).thenReturn(Optional.empty());
        when(credentialRepository.save(any(IntegrationCredential.class))).thenAnswer(invocation -> {
            IntegrationCredential c = invocation.getArgument(0);
            c.setId(501L);
            c.setCreatedAt(LocalDateTime.now());
            c.setUpdatedAt(LocalDateTime.now());
            return c;
        });

        StoreCredentialRequest req = StoreCredentialRequest.builder()
                .credentialType(CredentialType.API_KEY)
                .credentials(Map.of("apiKey", "xoxb-real-slack-secret-1234"))
                .build();

        CredentialMetadataDto metadata = vaultService.storeCredential(adminPrincipal, 100L, req);

        assertThat(metadata).isNotNull();
        assertThat(metadata.getCredentialId()).isEqualTo(501L);
        assertThat(metadata.getInstanceId()).isEqualTo(100L);
        assertThat(metadata.getCredentialType()).isEqualTo(CredentialType.API_KEY);
        assertThat(metadata.getStatus()).isEqualTo(CredentialStatus.ACTIVE);
        assertThat(metadata.isPresent()).isTrue();
        assertThat(metadata.getKeyVersion()).isEqualTo("v1");

        // Verify that credentialRepository received encrypted payload, not plaintext
        verify(credentialRepository).save(argThat(c -> {
            assertThat(c.getEncryptedPayload()).isNotBlank();
            assertThat(c.getEncryptedPayload()).doesNotContain("xoxb-real-slack-secret-1234");
            assertThat(c.getNonce()).isNotBlank();
            return true;
        }));
    }

    @Test
    @DisplayName("Should reject storing credentials if user is unauthorized for company instance")
    void testStoreCredentialUnauthorized() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(authorizationService.hasCapability(eq(userPrincipal), eq(IntegrationCapability.MANAGE_CREDENTIALS), eq(IntegrationScope.COMPANY), eq(10L)))
                .thenReturn(false);

        StoreCredentialRequest req = StoreCredentialRequest.builder()
                .credentialType(CredentialType.API_KEY)
                .credentials(Map.of("apiKey", "test-key"))
                .build();

        assertThatThrownBy(() -> vaultService.storeCredential(userPrincipal, 100L, req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("MANAGE_CREDENTIALS");
    }

    @Test
    @DisplayName("Should decrypt credentials for authorized backend caller")
    void testGetDecryptedCredentialsSuccess() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(authorizationService.hasCapability(eq(adminPrincipal), eq(IntegrationCapability.MANAGE_CREDENTIALS), eq(IntegrationScope.COMPANY), eq(10L)))
                .thenReturn(true);

        String aad = "instanceKey:inst-company-slack-100|provider:slack|scope:COMPANY";
        var encPayload = encryptionService.encrypt("{\"apiKey\":\"decrypted-slack-key\"}", aad);

        IntegrationCredential stored = IntegrationCredential.builder()
                .id(1L)
                .instanceId(100L)
                .providerId("slack")
                .credentialType(CredentialType.API_KEY)
                .encryptedPayload(encPayload.cipherText())
                .nonce(encPayload.nonce())
                .keyVersion(encPayload.keyVersion())
                .algorithm(encPayload.algorithm())
                .status(CredentialStatus.ACTIVE)
                .build();

        when(credentialRepository.findByInstanceId(100L)).thenReturn(Optional.of(stored));

        Map<String, String> creds = vaultService.getDecryptedCredentials(adminPrincipal, 100L);
        assertThat(creds).containsEntry("apiKey", "decrypted-slack-key");
    }

    @Test
    @DisplayName("Should refuse decrypting revoked credentials")
    void testGetDecryptedCredentialsRevokedRefusal() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(authorizationService.hasCapability(eq(adminPrincipal), eq(IntegrationCapability.MANAGE_CREDENTIALS), eq(IntegrationScope.COMPANY), eq(10L)))
                .thenReturn(true);

        IntegrationCredential stored = IntegrationCredential.builder()
                .id(1L)
                .instanceId(100L)
                .status(CredentialStatus.REVOKED)
                .build();

        when(credentialRepository.findByInstanceId(100L)).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> vaultService.getDecryptedCredentials(adminPrincipal, 100L))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("REVOKED");
    }

    @Test
    @DisplayName("Should rotate credential with new payload and record rotation timestamp")
    void testRotateCredentialSuccess() {
        when(instanceRepository.findById(100L)).thenReturn(Optional.of(companyInstance));
        when(authorizationService.hasCapability(eq(adminPrincipal), eq(IntegrationCapability.MANAGE_CREDENTIALS), eq(IntegrationScope.COMPANY), eq(10L)))
                .thenReturn(true);

        IntegrationCredential existing = IntegrationCredential.builder()
                .id(1L)
                .instanceId(100L)
                .providerId("slack")
                .credentialType(CredentialType.API_KEY)
                .encryptedPayload("old-cipher")
                .nonce("old-nonce")
                .keyVersion("v1")
                .status(CredentialStatus.ACTIVE)
                .build();

        when(credentialRepository.findByInstanceId(100L)).thenReturn(Optional.of(existing));
        when(credentialRepository.save(any(IntegrationCredential.class))).thenAnswer(i -> i.getArgument(0));

        RotateCredentialRequest req = RotateCredentialRequest.builder()
                .newCredentials(Map.of("apiKey", "new-rotated-token"))
                .reason("Quarterly secret rotation")
                .build();

        CredentialMetadataDto metadata = vaultService.rotateCredential(adminPrincipal, 100L, req);

        assertThat(metadata.getLastRotatedAt()).isNotNull();
        assertThat(metadata.getStatus()).isEqualTo(CredentialStatus.ACTIVE);
    }
}
