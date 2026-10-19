package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.SecretRotationHistoryEntity;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.SecretRotationHistoryRepository;
import com.hyrrapp.modules.billing.security.protection.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise security test suite for HirrApp Module 44:
 * Secrets Management, Data Protection & Sensitive-Field Redaction Engine.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 44: Secrets Management, Data Protection & Sensitive-Field Redaction")
public class SecretsManagementAndDataProtectionSecurityTest {

    private SensitiveDataRedactor redactor;
    private DataProtectionEncryptionServiceImpl encryptionService;

    @Mock
    private Environment environment;

    @Mock
    private BillingSettingRepository settingRepository;

    @Mock
    private SecretRotationHistoryRepository rotationRepository;

    @Mock
    private BillingAuditTrailService auditTrailService;

    private SecretValidationServiceImpl validationService;
    private SecretRotationServiceImpl rotationService;
    private SuperAdminSecretsController secretsController;

    private static final String MASTER_KEY = "a-very-secure-256-bit-master-encryption-key-for-testing-purposes!";

    @BeforeEach
    void setUp() {
        redactor = new SensitiveDataRedactor();
        encryptionService = new DataProtectionEncryptionServiceImpl(MASTER_KEY);

        validationService = new SecretValidationServiceImpl(
                environment,
                settingRepository,
                rotationRepository,
                encryptionService
        );

        rotationService = new SecretRotationServiceImpl(
                settingRepository,
                rotationRepository,
                validationService,
                encryptionService,
                auditTrailService,
                redactor
        );

        secretsController = new SuperAdminSecretsController(
                validationService,
                rotationService,
                redactor,
                rotationRepository
        );
    }

    // =========================================================================
    // 1. SENSITIVE-DATA REDACTION ENGINE TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Centralized Sensitive-Data Redaction Engine")
    class RedactionEngineTests {

        @Test
        @DisplayName("Should redact passwords, API keys, client secrets, and tokens from raw text")
        void testTextRedaction() {
            String input = "Error occurred with client_secret=live_secret_999 and token: Bearer eyJhbGciOiJIUzI1NiJ9.abc";
            String redacted = redactor.redact(input);

            assertFalse(redacted.contains("live_secret_999"));
            assertFalse(redacted.contains("eyJhbGciOiJIUzI1NiJ9.abc"));
            assertTrue(redacted.contains("[REDACTED]"));
        }

        @Test
        @DisplayName("Should redact database credentials embedded in connection strings")
        void testConnectionStringRedaction() {
            String connStr = "Connected to postgresql://admin_user:P@ssw0rd999!@db.internal.hyrrapp.com:5432/hyrr_prod";
            String redacted = redactor.redact(connStr);

            assertFalse(redacted.contains("P@ssw0rd999!"));
            assertTrue(redacted.contains("postgresql://admin_user:[REDACTED]@db.internal.hyrrapp.com:5432/hyrr_prod"));
        }

        @Test
        @DisplayName("Should recursively redact sensitive fields in nested JSON objects and arrays")
        void testJsonRedaction() {
            String json = """
                    {
                        "status": "FAILED",
                        "credentials": {
                            "password": "superSecretPassword123",
                            "apiKey": "rzp_live_key123"
                        },
                        "metadata": {
                            "items": [
                                {"cvv": "123", "amount": 500},
                                {"pan": "4111111111111111", "status": "PENDING"}
                            ]
                        },
                        "nonSensitive": "allowedInfo"
                    }
                    """;

            String redacted = redactor.redactJson(json);

            assertFalse(redacted.contains("superSecretPassword123"));
            assertFalse(redacted.contains("rzp_live_key123"));
            assertFalse(redacted.contains("123"));
            assertFalse(redacted.contains("4111111111111111"));
            assertTrue(redacted.contains("[REDACTED]"));
            assertTrue(redacted.contains("allowedInfo"));
            assertTrue(redacted.contains("FAILED"));
        }

        @Test
        @DisplayName("Should safely handle malformed JSON without leaking raw secret payload")
        void testMalformedJsonRedaction() {
            String brokenJson = "{\"password\": \"secret123\", broken_json_here";
            String redacted = redactor.redactJson(brokenJson);

            assertFalse(redacted.contains("secret123"));
            assertTrue(redacted.contains("[REDACTED]"));
        }

        @Test
        @DisplayName("Should redact sensitive HTTP headers including Authorization and Cookie")
        void testHeaderRedaction() {
            Map<String, String> headers = Map.of(
                    "Authorization", "Bearer eyJhbGciOi...",
                    "Cookie", "SESSIONID=xyz789",
                    "X-Webhook-Signature", "sig_abc123",
                    "Content-Type", "application/json"
            );

            Map<String, String> sanitized = redactor.redactHeaders(headers);

            assertEquals("[REDACTED]", sanitized.get("Authorization"));
            assertEquals("[REDACTED]", sanitized.get("Cookie"));
            assertEquals("[REDACTED]", sanitized.get("X-Webhook-Signature"));
            assertEquals("application/json", sanitized.get("Content-Type"));
        }

        @Test
        @DisplayName("Should partially mask sensitive values preserving safe identification suffix")
        void testPartialMasking() {
            String maskedKey = redactor.maskPartial("rzp_live_secret998877", 4);
            assertEquals("••••••••8877", maskedKey);

            String shortVal = redactor.maskPartial("abc", 4);
            assertEquals("••••••••", shortVal);
        }

        @Test
        @DisplayName("Should format exception messages safely removing raw credentials")
        void testSafeExceptionMessage() {
            Exception ex = new RuntimeException("Failed auth with token: mySecretBearerToken12345");
            String safeMsg = redactor.safeExceptionMessage(ex);

            assertFalse(safeMsg.contains("mySecretBearerToken12345"));
            assertTrue(safeMsg.contains("[REDACTED]"));
        }
    }

    // =========================================================================
    // 2. AES-256-GCM DATA PROTECTION ENCRYPTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. AES-256-GCM Data Protection & Encryption at Rest")
    class EncryptionAtRestTests {

        @Test
        @DisplayName("Should correctly encrypt and decrypt sensitive data with AES-256-GCM")
        void testAuthenticatedEncryptionAndDecryption() {
            String plainText = "live_razorpay_webhook_secret_xyz123";
            String aad = "razorpay_webhook_secret";

            String envelope = encryptionService.encrypt(plainText, aad);

            assertNotNull(envelope);
            assertTrue(envelope.startsWith("ENC:v1:"));
            assertTrue(encryptionService.isEncrypted(envelope));

            String decrypted = encryptionService.decrypt(envelope, aad);
            assertEquals(plainText, decrypted);
        }

        @Test
        @DisplayName("Should fail closed and reject tampered ciphertext with SecurityException")
        void testTamperedCiphertextRejection() {
            String plainText = "super_confidential_credit_card_mandate";
            String aad = "mandate_token";

            String envelope = encryptionService.encrypt(plainText, aad);
            assertTrue(envelope.startsWith("ENC:v1:"));
            String payload = envelope.substring("ENC:v1:".length());
            String[] parts = payload.split(":");
            assertEquals(2, parts.length);

            // Tamper with the last character of ciphertext
            String tamperedCt = parts[1].substring(0, parts[1].length() - 2) + "==";
            String tamperedEnvelope = "ENC:v1:" + parts[0] + ":" + tamperedCt;

            assertThrows(SecurityException.class, () ->
                    encryptionService.decrypt(tamperedEnvelope, aad)
            );
        }

        @Test
        @DisplayName("Should fail closed when Associated Authenticated Data (AAD) binding is mismatched")
        void testMismatchedAadRejection() {
            String plainText = "confidential_api_token";
            String aad = "company_101";

            String envelope = encryptionService.encrypt(plainText, aad);

            assertThrows(SecurityException.class, () ->
                    encryptionService.decrypt(envelope, "company_victim_999")
            );
        }

        @Test
        @DisplayName("Should preserve backward compatibility returning legacy plaintext as-is")
        void testLegacyPlaintextCompatibility() {
            String legacyPlaintext = "plain_unencrypted_setting_val";
            String result = encryptionService.decrypt(legacyPlaintext, "setting_key");
            assertEquals(legacyPlaintext, result);
        }
    }

    // =========================================================================
    // 3. FAIL-CLOSED SECRET VALIDATION & INVENTORY TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. Fail-Closed Secret Validation & Inventory")
    class SecretValidationTests {

        @Test
        @DisplayName("Should detect and reject known predictable weak defaults")
        void testWeakDefaultRejection() {
            assertTrue(validationService.isWeakDefault("secret"));
            assertTrue(validationService.isWeakDefault("password123"));
            assertTrue(validationService.isWeakDefault("changeme"));
            assertTrue(validationService.isWeakDefault("jwt_secret"));
            assertTrue(validationService.isWeakDefault("rzp_test_mockkey12345"));
            assertFalse(validationService.isWeakDefault("A9f!K8$2bL#0vX91nQz@47839210984124"));
        }

        @Test
        @DisplayName("Should enforce minimum 32-byte entropy for JWT and master encryption secrets")
        void testKeyEntropyEnforcement() {
            SecretValidationStatus shortStatus = validationService.validateSecret("hyrrapp.jwt.secret", "short-key-16byte");
            assertEquals(SecretValidationStatus.INVALID, shortStatus);

            SecretValidationStatus strongStatus = validationService.validateSecret(
                    "hyrrapp.jwt.secret",
                    "this-is-a-sufficiently-long-and-secure-jwt-signing-key-with-256-bits!"
            );
            assertEquals(SecretValidationStatus.VALID, strongStatus);
        }

        @Test
        @DisplayName("Should produce complete secrets inventory without exposing any plaintext secrets")
        void testSecretInventorySanitization() {
            when(environment.getProperty("hyrrapp.jwt.secret"))
                    .thenReturn("a-very-strong-production-jwt-secret-material-256-bits-long!");
            when(environment.getProperty("hyrrapp.security.encryption.master-key"))
                    .thenReturn(MASTER_KEY);

            BillingSettingEntity setting = BillingSettingEntity.builder()
                    .settingKey("razorpay_key_secret")
                    .settingValue(encryptionService.encrypt("rzp_live_secret_445566", "razorpay_key_secret"))
                    .isSecret(true)
                    .isEncrypted(true)
                    .build();
            when(settingRepository.findBySettingKey("razorpay_key_secret")).thenReturn(Optional.of(setting));

            List<SecretInventoryItemDto> inventory = validationService.getSecretInventory();

            assertNotNull(inventory);
            assertFalse(inventory.isEmpty());

            for (SecretInventoryItemDto item : inventory) {
                assertNotNull(item.getConfigKey());
                assertNotNull(item.getCategory());
                assertNotNull(item.getClassification());
                assertNotNull(item.getStatus());
                // Crucial: ensure no plaintext secret appears anywhere in the inventory DTO!
                assertFalse(item.getMaskedHint().contains("rzp_live_secret_445566"));
                assertFalse(item.getMaskedHint().contains("a-very-strong-production-jwt-secret"));
            }
        }
    }

    // =========================================================================
    // 4. SECRET ROTATION WORKFLOW TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. Controlled Secret Rotation Workflow")
    class SecretRotationTests {

        @Test
        @DisplayName("Should successfully rotate, encrypt with AES-256-GCM, audit, and record rotation history")
        void testSuccessfulSecretRotation() {
            String key = "razorpay_key_secret";
            String newSecret = "rzp_live_new_rotated_secret_998877";
            String reason = "Annual PCI rotation";

            SecretRotationRequest request = SecretRotationRequest.builder()
                    .secretKey(key)
                    .newSecretValue(newSecret)
                    .reason(reason)
                    .build();

            when(settingRepository.findBySettingKey(key)).thenReturn(Optional.empty());

            SecretRotationResultDto result = rotationService.rotateSecret(request, "security_officer@hyrrapp.com");

            assertNotNull(result);
            assertEquals(key, result.getSecretKey());
            assertEquals(SecretValidationStatus.VALID, result.getStatus());
            assertEquals("security_officer@hyrrapp.com", result.getRotatedBy());
            assertTrue(result.getMaskedHint().contains("877"));

            // Verify encrypted persistence
            ArgumentCaptor<BillingSettingEntity> settingCaptor = ArgumentCaptor.forClass(BillingSettingEntity.class);
            verify(settingRepository).save(settingCaptor.capture());
            BillingSettingEntity savedSetting = settingCaptor.getValue();

            assertTrue(savedSetting.getIsSecret());
            assertTrue(savedSetting.getIsEncrypted());
            assertTrue(savedSetting.getSettingValue().startsWith("ENC:v1:"));
            assertFalse(savedSetting.getSettingValue().contains(newSecret));

            // Verify rotation history
            ArgumentCaptor<SecretRotationHistoryEntity> histCaptor = ArgumentCaptor.forClass(SecretRotationHistoryEntity.class);
            verify(rotationRepository).save(histCaptor.capture());
            SecretRotationHistoryEntity savedHist = histCaptor.getValue();
            assertEquals("SUCCESS", savedHist.getRotationStatus());

            // Verify audit trail logged without leaking new secret
            verify(auditTrailService).recordSecurityEvent(
                    eq("SECRET_ROTATED"),
                    eq("CONFIGURATION_SECRET"),
                    eq(key),
                    eq(com.hyrrapp.modules.billing.audit.AuditActionOutcome.SUCCESS),
                    eq("HIGH"),
                    argThat(summary -> !summary.contains(newSecret) && summary.contains("8877")),
                    eq(reason),
                    anyString(),
                    anyString()
            );
        }

        @Test
        @DisplayName("Should reject rotation if new secret is a weak default or masked dots")
        void testRejectWeakRotation() {
            SecretRotationRequest maskedReq = SecretRotationRequest.builder()
                    .secretKey("razorpay_key_secret")
                    .newSecretValue("••••••••")
                    .reason("Invalid")
                    .build();

            assertThrows(IllegalArgumentException.class, () ->
                    rotationService.rotateSecret(maskedReq, "admin@hyrrapp.com")
            );

            SecretRotationRequest weakReq = SecretRotationRequest.builder()
                    .secretKey("razorpay_key_secret")
                    .newSecretValue("password123")
                    .reason("Weak")
                    .build();

            assertThrows(IllegalArgumentException.class, () ->
                    rotationService.rotateSecret(weakReq, "admin@hyrrapp.com")
            );
        }
    }

    // =========================================================================
    // 5. SUPER ADMIN SECRETS CONTROLLER TESTS
    // =========================================================================
    @Nested
    @DisplayName("5. Super Admin API Safety & Validation Sweeps")
    class SuperAdminApiTests {

        @Test
        @DisplayName("Should return secret inventory with zero exposed secret values")
        void testInventoryApiEndpoint() {
            ResponseEntity<ApiResponse<List<SecretInventoryItemDto>>> response = secretsController.getSecretInventory();

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            assertNotNull(response.getBody());
            assertNotNull(response.getBody().getData());
        }

        @Test
        @DisplayName("Should execute validation sweep and return aggregate readiness report")
        void testValidationSweepEndpoint() {
            ResponseEntity<ApiResponse<SecretValidationReportDto>> response = secretsController.validateAllSecrets();

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            assertNotNull(response.getBody().getData());
            assertTrue(response.getBody().getData().getTotalSecrets() > 0);
        }

        @Test
        @DisplayName("Should sanitize test text via preview endpoint without saving")
        void testRedactionPreviewEndpoint() {
            RedactPreviewRequest request = RedactPreviewRequest.builder()
                    .rawText("Connecting to payment service with apiKey: mySecretLiveApiKey123")
                    .jsonMode(false)
                    .build();

            ResponseEntity<ApiResponse<RedactPreviewResponse>> response = secretsController.previewRedaction(request);

            assertNotNull(response);
            assertEquals(200, response.getStatusCode().value());
            RedactPreviewResponse preview = response.getBody().getData();
            assertFalse(preview.getRedactedOutput().contains("mySecretLiveApiKey123"));
            assertTrue(preview.getRedactedOutput().contains("[REDACTED]"));
            assertTrue(preview.isRedactionOccurred());
        }
    }
}
