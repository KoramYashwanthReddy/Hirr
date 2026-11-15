package com.hyrrapp.modules.support.security.protection;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.protection.dto.*;
import com.hyrrapp.modules.support.security.protection.entity.SupportEncryptionKeyEntity;
import com.hyrrapp.modules.support.security.protection.entity.SupportServiceIdentityEntity;
import com.hyrrapp.modules.support.security.protection.repository.SupportEncryptionKeyRepository;
import com.hyrrapp.modules.support.security.protection.repository.SupportKeyRotationHistoryRepository;
import com.hyrrapp.modules.support.security.protection.repository.SupportServiceIdentityRepository;
import com.hyrrapp.modules.support.security.protection.repository.SupportWebhookEndpointRepository;
import com.hyrrapp.modules.support.security.protection.service.SupportJwtKeyRegistry;
import com.hyrrapp.modules.support.security.protection.service.impl.SupportEncryptionServiceImpl;
import com.hyrrapp.modules.support.security.protection.service.impl.SupportSecretManagementServiceImpl;
import com.hyrrapp.modules.support.security.protection.service.impl.SupportServiceIdentityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class SupportSecurityProtectionServiceTest {

    @Mock
    private SupportEncryptionKeyRepository keyRepository;

    @Mock
    private SupportKeyRotationHistoryRepository rotationRepository;

    @Mock
    private SupportServiceIdentityRepository serviceIdentityRepository;

    @Mock
    private SupportWebhookEndpointRepository webhookEndpointRepository;

    @Mock
    private Environment environment;

    private SupportEncryptionServiceImpl encryptionService;
    private SupportServiceIdentityServiceImpl serviceIdentityService;
    private SupportJwtKeyRegistry jwtKeyRegistry;
    private SupportSecretManagementServiceImpl secretManagementService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        when(keyRepository.findByKeyIdentifier(any())).thenReturn(Optional.empty());

        encryptionService = new SupportEncryptionServiceImpl(keyRepository, rotationRepository);
        encryptionService.init();

        serviceIdentityService = new SupportServiceIdentityServiceImpl(serviceIdentityRepository);

        jwtKeyRegistry = new SupportJwtKeyRegistry();
        jwtKeyRegistry.init();

        when(environment.getActiveProfiles()).thenReturn(new String[]{"test"});

        secretManagementService = new SupportSecretManagementServiceImpl(
                encryptionService,
                jwtKeyRegistry,
                serviceIdentityService,
                rotationRepository,
                webhookEndpointRepository,
                objectMapper,
                environment
        );
    }

    @Test
    void testAesGcmEncryptionAndDecryption_Success() {
        String plaintext = "Confidential customer diagnostics payload 9921";
        String aad = "SUPPORT_TICKET:TCK-9921:internal_note";

        EncryptionResultDto encResult = encryptionService.encrypt(plaintext, aad);
        assertNotNull(encResult);
        assertNotNull(encResult.getSerializedEnvelope());
        assertTrue(encResult.getSerializedEnvelope().startsWith("v1:"));
        assertTrue(encResult.isAadBound());

        String decrypted = encryptionService.decrypt(encResult.getSerializedEnvelope(), aad);
        assertEquals(plaintext, decrypted);
    }

    @Test
    void testAesGcmUniqueNoncePerOperation() {
        String plaintext = "Repeated diagnostic string";
        String aad = "SUPPORT_TICKET:TCK-1:diagnostic";

        EncryptionResultDto res1 = encryptionService.encrypt(plaintext, aad);
        EncryptionResultDto res2 = encryptionService.encrypt(plaintext, aad);

        assertNotEquals(res1.getStructuredEnvelope().getIv(), res2.getStructuredEnvelope().getIv(),
                "Nonce (IV) must be cryptographically unique per encryption");
        assertNotEquals(res1.getSerializedEnvelope(), res2.getSerializedEnvelope(),
                "Ciphertexts must differ even for identical plaintexts");
    }

    @Test
    void testAesGcmTamperedCiphertext_FailsClosed() {
        String plaintext = "Tamper evidence test payload";
        String aad = "SUPPORT_TICKET:TCK-10:note";

        EncryptionResultDto encResult = encryptionService.encrypt(plaintext, aad);
        String envelope = encResult.getSerializedEnvelope();

        // Tamper with the ciphertext segment
        String[] parts = envelope.split(":", 4);
        String tamperedCipher = parts[3].substring(0, parts[3].length() - 4) + "AAAA";
        String tamperedEnvelope = String.format("%s:%s:%s:%s", parts[0], parts[1], parts[2], tamperedCipher);

        assertThrows(SecurityException.class, () -> {
            encryptionService.decrypt(tamperedEnvelope, aad);
        }, "Tampered ciphertext must fail GCM authentication tag verification");
    }

    @Test
    void testAesGcmAadMismatch_FailsClosed() {
        String plaintext = "Cross-ticket payload injection test";
        String originalAad = "SUPPORT_TICKET:TCK-1001:internal_note";
        String attackerAad = "SUPPORT_TICKET:TCK-9999:internal_note";

        EncryptionResultDto encResult = encryptionService.encrypt(plaintext, originalAad);

        assertThrows(SecurityException.class, () -> {
            encryptionService.decrypt(encResult.getSerializedEnvelope(), attackerAad);
        }, "Decryption with mismatched AAD context must fail closed");
    }

    @Test
    void testAesGcmKeyRotation_MultiKeySupport() {
        String plaintext = "Preserved retained key test payload";
        String aad = "SUPPORT_TICKET:TCK-55:note";

        // Encrypt with initial active key
        EncryptionResultDto v1Result = encryptionService.encrypt(plaintext, aad);
        String v1Kid = v1Result.getKeyIdentifier();

        // Rotate key
        KeyRotationStatusDto rotation = encryptionService.rotateEncryptionKey("SEC_ADMIN", 7);
        assertNotNull(rotation);
        assertNotEquals(v1Kid, rotation.getNewKeyIdentifier());

        // Decrypt previously encrypted payload using retained key
        String decrypted = encryptionService.decrypt(v1Result.getSerializedEnvelope(), aad);
        assertEquals(plaintext, decrypted, "Retained key must decrypt data encrypted prior to rotation");
    }

    @Test
    void testServiceIdentityCreation_GeneratesHashedKey() {
        when(serviceIdentityRepository.findByServiceCode("SVC-LOGS")).thenReturn(Optional.empty());
        when(serviceIdentityRepository.save(any(SupportServiceIdentityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserPrincipal admin = createPrincipal("admin@hyrrapp.com", "ROLE_ADMIN");
        CreateServiceIdentityRequest req = CreateServiceIdentityRequest.builder()
                .serviceCode("SVC-LOGS")
                .serviceName("Logs Dispatcher")
                .allowedScopes("support:audit:read")
                .rateLimitRpm(150)
                .build();

        ServiceKeyIssuedResponse issued = serviceIdentityService.createServiceIdentity(req, admin);

        assertNotNull(issued);
        assertEquals("SVC-LOGS", issued.getServiceCode());
        assertTrue(issued.getRawApiKey().startsWith("hyrr_svc_live_"));
        assertEquals(issued.getApiKeyPrefix(), issued.getRawApiKey().substring(0, 14));

        verify(serviceIdentityRepository).save(argThat(entity ->
                !entity.getApiKeyHash().contains("hyrr_svc_live_") &&
                entity.getApiKeyHash().length() == 64
        ));
    }

    @Test
    void testServiceIdentityAuthentication_ConstantTimeSuccess() {
        when(serviceIdentityRepository.findByServiceCode("SVC-AUTH-TEST")).thenReturn(Optional.empty());
        when(serviceIdentityRepository.save(any(SupportServiceIdentityEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UserPrincipal admin = createPrincipal("admin@hyrrapp.com", "ROLE_ADMIN");
        CreateServiceIdentityRequest req = CreateServiceIdentityRequest.builder()
                .serviceCode("SVC-AUTH-TEST")
                .serviceName("Auth Tester")
                .allowedScopes("support:ticket:read")
                .build();

        ServiceKeyIssuedResponse issued = serviceIdentityService.createServiceIdentity(req, admin);
        String rawKey = issued.getRawApiKey();

        SupportServiceIdentityEntity entity = SupportServiceIdentityEntity.builder()
                .serviceCode("SVC-AUTH-TEST")
                .serviceName("Auth Tester")
                .apiKeyPrefix(issued.getApiKeyPrefix())
                .apiKeyHash(computeSha256Hex(rawKey))
                .allowedScopes("support:ticket:read")
                .status("ACTIVE")
                .build();

        when(serviceIdentityRepository.findByApiKeyHash(anyString())).thenReturn(Optional.of(entity));

        Optional<SupportServiceIdentityEntity> authResult = serviceIdentityService.authenticateServiceKey(rawKey);
        assertTrue(authResult.isPresent());
        assertEquals("SVC-AUTH-TEST", authResult.get().getServiceCode());

        Optional<SupportServiceIdentityEntity> badAuth = serviceIdentityService.authenticateServiceKey("hyrr_svc_live_invalid_key_9999");
        when(serviceIdentityRepository.findByApiKeyHash(computeSha256Hex("hyrr_svc_live_invalid_key_9999")))
                .thenReturn(Optional.empty());
        assertTrue(serviceIdentityService.authenticateServiceKey("hyrr_svc_live_invalid_key_9999").isEmpty());
    }

    @Test
    void testWebhookVerification_ValidHmacAndReplayWindow() throws Exception {
        String payload = "{\"event\":\"ticket.created\",\"id\":\"TCK-100\"}";
        String secret = "test-webhook-secret-key-123456789012345";
        long nowSeconds = System.currentTimeMillis() / 1000L;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sigBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : sigBytes) sb.append(String.format("%02x", b));
        String signatureHex = "sha256=" + sb.toString();

        // 1. Valid signature and fresh timestamp
        WebhookVerificationRequest validReq = WebhookVerificationRequest.builder()
                .payload(payload)
                .signatureHeader(signatureHex)
                .explicitSecret(secret)
                .timestamp(nowSeconds)
                .build();

        WebhookVerificationResultDto validRes = secretManagementService.verifyWebhookSignature(validReq);
        assertTrue(validRes.isValid());
        assertTrue(validRes.isTimestampValid());

        // 2. Expired timestamp (> 300 seconds drift)
        WebhookVerificationRequest expiredReq = WebhookVerificationRequest.builder()
                .payload(payload)
                .signatureHeader(signatureHex)
                .explicitSecret(secret)
                .timestamp(nowSeconds - 400L) // 400s old
                .build();

        WebhookVerificationResultDto expiredRes = secretManagementService.verifyWebhookSignature(expiredReq);
        assertFalse(expiredRes.isValid());
        assertFalse(expiredRes.isTimestampValid());
        assertTrue(expiredRes.getReason().contains("Replay attack protection"));
    }

    @Test
    void testAuditorZeroMutationGuard_BlocksMutations() {
        UserPrincipal auditor = createPrincipal("auditor@hyrrapp.com", "ROLE_SUPPORT_AUDITOR");

        CreateServiceIdentityRequest req = CreateServiceIdentityRequest.builder()
                .serviceCode("SVC-AUDITOR-FAIL")
                .serviceName("Test")
                .allowedScopes("read")
                .build();

        assertThrows(SecurityException.class, () -> {
            serviceIdentityService.createServiceIdentity(req, auditor);
        }, "Auditor must be blocked from creating service identities");

        KeyRotationRequest rotReq = KeyRotationRequest.builder()
                .keyCategory("APP_ENCRYPTION_KEY")
                .build();

        assertThrows(SecurityException.class, () -> {
            secretManagementService.initiateKeyRotation(rotReq, auditor);
        }, "Auditor must be blocked from initiating key rotation");
    }

    private UserPrincipal createPrincipal(String email, String role) {
        return UserPrincipal.builder()
                .id(1L)
                .email(email)
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .build();
    }

    private String computeSha256Hex(String input) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

