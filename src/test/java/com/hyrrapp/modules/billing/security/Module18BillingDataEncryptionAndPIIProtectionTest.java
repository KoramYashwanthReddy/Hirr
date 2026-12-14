package com.hyrrapp.modules.billing.security;

import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.idempotency.BillingIdempotencyEntity;
import com.hyrrapp.modules.billing.idempotency.BillingIdempotencyRepository;
import com.hyrrapp.modules.billing.invoice.service.LocalFileSystemInvoiceStorageService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.security.protection.*;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventEntity;
import com.hyrrapp.modules.billing.webhook.BillingWebhookEventRepository;
import com.hyrrapp.modules.billing.webhook.WebhookProcessingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Module 18 Test Suite: Billing Data Encryption, PII Protection & Key Management.
 * Verifies:
 * 1. Cryptographic AES-256-GCM operations, random nonces, tamper detection, and fail-safe handling.
 * 2. Multi-version keyring management, active key rotation, historical readability, and re-encryption.
 * 3. JPA EncryptedStringConverter roundtrip and backward-compatible legacy plaintext handling.
 * 4. Centralized logging, token, PAN, and exception redaction.
 * 5. Document storage path traversal prevention and temporary file cleanup.
 * 6. Automated data retention, minimization, and audit recording.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 18: Billing Data Encryption, PII Protection & Key Management")
public class Module18BillingDataEncryptionAndPIIProtectionTest {

    private static final String MASTER_KEY_V1 = "Test-Master-Secret-Encryption-Key-256Bits-01";
    private static final String MASTER_KEY_V2 = "Test-Master-Secret-Encryption-Key-256Bits-02";

    // =========================================================================
    // 1. CRYPTOGRAPHIC INTEGRITY & AES-256-GCM TESTS
    // =========================================================================
    @Nested
    @DisplayName("1. Authenticated Cryptographic Engine (AES-256-GCM)")
    class CryptographicEngineTests {

        private DataProtectionEncryptionServiceImpl encryptionService;

        @BeforeEach
        void setUp() {
            encryptionService = new DataProtectionEncryptionServiceImpl(MASTER_KEY_V1, "v1");
        }

        @Test
        @DisplayName("Valid plaintext can be encrypted and decrypted correctly with AAD")
        void testValidPlaintextEncryptionDecryptionRoundtrip() {
            String plainText = "22AAAAA0000A1Z5"; // Confidential Tax ID
            String associatedData = "FIELD_ENCRYPTION";

            String envelope = encryptionService.encrypt(plainText, associatedData);

            assertThat(envelope).startsWith("ENC:v1:");
            assertThat(encryptionService.isEncrypted(envelope)).isTrue();

            String decrypted = encryptionService.decrypt(envelope, associatedData);
            assertThat(decrypted).isEqualTo(plainText);
        }

        @Test
        @DisplayName("Different encryption operations produce unique random nonces (IVs) for identical plaintext")
        void testRandomNonceUniqueness() {
            String plainText = "42 Main Street, Bangalore, Karnataka";
            String associatedData = "billing_address";

            String envelope1 = encryptionService.encrypt(plainText, associatedData);
            String envelope2 = encryptionService.encrypt(plainText, associatedData);

            assertThat(envelope1).isNotEqualTo(envelope2); // Different nonces yield distinct ciphertexts!

            // Both decrypt to identical plaintext
            assertThat(encryptionService.decrypt(envelope1, associatedData)).isEqualTo(plainText);
            assertThat(encryptionService.decrypt(envelope2, associatedData)).isEqualTo(plainText);
        }

        @Test
        @DisplayName("Tampered ciphertext fails authentication tag verification safely")
        void testCiphertextTamperingDetected() {
            String plainText = "Secret Account Note";
            String envelope = encryptionService.encrypt(plainText, "account_note");

            // Tamper with a byte in the middle of the ciphertext / tag
            int targetPos = envelope.lastIndexOf(':') + 4;
            char original = envelope.charAt(targetPos);
            char replaced = original == 'x' ? 'y' : 'x';
            String tamperedEnvelope = envelope.substring(0, targetPos) + replaced + envelope.substring(targetPos + 1);

            assertThatThrownBy(() -> encryptionService.decrypt(tamperedEnvelope, "account_note"))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("authentication tag verification failed");
        }

        @Test
        @DisplayName("Decryption with mismatched Associated Authenticated Data (AAD) fails verification")
        void testAssociatedDataMismatchFails() {
            String plainText = "Sensitive PII Data";
            String envelope = encryptionService.encrypt(plainText, "CORRECT_AAD");

            assertThatThrownBy(() -> encryptionService.decrypt(envelope, "WRONG_AAD"))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("authentication tag verification failed");
        }

        @Test
        @DisplayName("Unknown or unconfigured key version fails safely without leaking secrets")
        void testUnknownKeyVersionFailsSafely() {
            String fakeEnvelope = "ENC:v99:1234567890123456:abcdefghijklmnop";

            assertThatThrownBy(() -> encryptionService.decrypt(fakeEnvelope, "AAD"))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Unknown or unconfigured encryption key version: v99")
                    .hasMessageNotContaining(MASTER_KEY_V1);
        }

        @Test
        @DisplayName("Legacy unencrypted plaintext passes through decrypt() unchanged for backward compatibility")
        void testLegacyPlaintextPassthrough() {
            String legacyPlaintext = "Legacy Unencrypted Address Line 1";

            String result = encryptionService.decrypt(legacyPlaintext, "address");
            assertThat(result).isEqualTo(legacyPlaintext);
            assertThat(encryptionService.isEncrypted(legacyPlaintext)).isFalse();
        }
    }

    // =========================================================================
    // 2. KEY MANAGEMENT & KEY ROTATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("2. Multi-Version Keyring & Zero-Downtime Key Rotation")
    class KeyManagementAndRotationTests {

        private DataProtectionEncryptionServiceImpl encryptionService;

        @Mock
        private BillingSettingRepository settingRepository;
        @Mock
        private BillingAccountRepository billingAccountRepository;
        @Mock
        private BillingAuditTrailService auditTrailService;

        private BillingDataReencryptionServiceImpl reencryptionService;

        @BeforeEach
        void setUp() {
            encryptionService = new DataProtectionEncryptionServiceImpl(MASTER_KEY_V1, "v1");
            reencryptionService = new BillingDataReencryptionServiceImpl(
                    settingRepository,
                    billingAccountRepository,
                    encryptionService,
                    auditTrailService
            );
        }

        @Test
        @DisplayName("Dynamic key registration and active version rotation preserves historical readability")
        void testKeyRotationAndHistoricalDecryption() {
            String plainV1 = "Sensitive data encrypted under v1";
            String envelopeV1 = encryptionService.encrypt(plainV1, "PII");

            assertThat(envelopeV1).startsWith("ENC:v1:");

            // Operator introduces v2 key and activates it
            encryptionService.registerKey("v2", MASTER_KEY_V2, true);

            assertThat(encryptionService.getActiveKeyVersion()).isEqualTo("v2");
            assertThat(encryptionService.getConfiguredKeyVersions()).contains("v1", "v2");

            // New data is encrypted under v2
            String plainV2 = "Sensitive data encrypted under v2";
            String envelopeV2 = encryptionService.encrypt(plainV2, "PII");

            assertThat(envelopeV2).startsWith("ENC:v2:");

            // Historical v1 data remains 100% decryptable!
            assertThat(encryptionService.decrypt(envelopeV1, "PII")).isEqualTo(plainV1);
            assertThat(encryptionService.decrypt(envelopeV2, "PII")).isEqualTo(plainV2);
        }

        @Test
        @DisplayName("reencrypt() upgrades historical v1 envelope to active v2 key")
        void testReencryptionUpgradesToActiveKey() {
            String secretText = "Webhook Secret Token";
            String envelopeV1 = encryptionService.encrypt(secretText, "webhook_secret");

            assertThat(envelopeV1).startsWith("ENC:v1:");

            // Rotate active key to v2
            encryptionService.registerKey("v2", MASTER_KEY_V2, true);

            // Re-encrypt
            String envelopeV2 = encryptionService.reencrypt(envelopeV1, "webhook_secret");

            assertThat(envelopeV2).startsWith("ENC:v2:");
            assertThat(envelopeV2).isNotEqualTo(envelopeV1);

            // Verifies it decrypts to original secret
            assertThat(encryptionService.decrypt(envelopeV2, "webhook_secret")).isEqualTo(secretText);
        }

        @Test
        @DisplayName("Batch re-encryption service migrates historical billing settings to new key version")
        void testBatchReencryptionOfBillingSettings() {
            encryptionService.registerKey("v2", MASTER_KEY_V2, true);

            String oldVal1 = encryptionService.encrypt("rzp_secret_old_1", "razorpay_key_secret");
            String oldVal2 = encryptionService.encrypt("rzp_wh_secret_old_2", "razorpay_webhook_secret");

            BillingSettingEntity s1 = BillingSettingEntity.builder()
                    .settingKey("razorpay_key_secret")
                    .settingValue(oldVal1)
                    .keyVersion("v1")
                    .isEncrypted(true)
                    .isSecret(true)
                    .build();

            BillingSettingEntity s2 = BillingSettingEntity.builder()
                    .settingKey("razorpay_webhook_secret")
                    .settingValue(oldVal2)
                    .keyVersion("v1")
                    .isEncrypted(true)
                    .isSecret(true)
                    .build();

            when(settingRepository.findSettingsNeedingReencryption(eq("v2"), any(Pageable.class)))
                    .thenReturn(List.of(s1, s2));

            int migrated = reencryptionService.reencryptBillingSettings("v2", 100);

            assertThat(migrated).isEqualTo(2);
            assertThat(s1.getKeyVersion()).isEqualTo("v2");
            assertThat(s1.getSettingValue()).startsWith("ENC:v2:");
            assertThat(s2.getKeyVersion()).isEqualTo("v2");
            assertThat(s2.getSettingValue()).startsWith("ENC:v2:");

            verify(settingRepository).saveAllAndFlush(any());
        }
    }

    // =========================================================================
    // 3. JPA ATTRIBUTE CONVERTER TESTS
    // =========================================================================
    @Nested
    @DisplayName("3. JPA AttributeConverter Transparent Field Encryption")
    class JpaAttributeConverterTests {

        private EncryptedStringConverter converter;
        private DataProtectionEncryptionServiceImpl encryptionService;

        @BeforeEach
        void setUp() {
            encryptionService = new DataProtectionEncryptionServiceImpl(MASTER_KEY_V1, "v1");
            converter = new EncryptedStringConverter(encryptionService);
            EncryptedStringConverter.setStaticEncryptionService(encryptionService);
        }

        @Test
        @DisplayName("Converts plaintext to encrypted envelope on database write")
        void testConvertToDatabaseColumnEncrypts() {
            String plainAddress = "100 Tech Park, Whitefield, Bangalore";
            String dbColumn = converter.convertToDatabaseColumn(plainAddress);

            assertThat(dbColumn).startsWith("ENC:v1:");
            assertThat(dbColumn).isNotEqualTo(plainAddress);
        }

        @Test
        @DisplayName("Converts encrypted envelope back to plaintext on database read")
        void testConvertToEntityAttributeDecrypts() {
            String plainTaxId = "29ABCDE1234F1Z5";
            String dbColumn = converter.convertToDatabaseColumn(plainTaxId);

            String entityAttribute = converter.convertToEntityAttribute(dbColumn);
            assertThat(entityAttribute).isEqualTo(plainTaxId);
        }

        @Test
        @DisplayName("Handles unencrypted legacy rows gracefully without errors")
        void testLegacyUnencryptedRowPassthrough() {
            String legacyPlain = "Legacy Plaintext Phone +919876543210";

            String entityAttr = converter.convertToEntityAttribute(legacyPlain);
            assertThat(entityAttr).isEqualTo(legacyPlain);
        }

        @Test
        @DisplayName("Null and blank values pass through without encryption")
        void testNullAndBlankHandling() {
            assertThat(converter.convertToDatabaseColumn(null)).isNull();
            assertThat(converter.convertToDatabaseColumn("")).isEqualTo("");
            assertThat(converter.convertToEntityAttribute(null)).isNull();
            assertThat(converter.convertToEntityAttribute("")).isEqualTo("");
        }
    }

    // =========================================================================
    // 4. LOGGING, TOKEN & PII REDACTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("4. Centralized Logging & Sensitive Data Redaction")
    class LoggingAndRedactionTests {

        private final SensitiveDataRedactor redactor = new SensitiveDataRedactor();

        @Test
        @DisplayName("Redacts Authorization Bearer tokens from logs")
        void testRedactBearerToken() {
            String logMessage = "Outgoing request with Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.xyz.abc";
            String sanitized = redactor.redact(logMessage);

            assertThat(sanitized).doesNotContain("eyJhbGciOi");
            assertThat(sanitized).contains("Bearer [REDACTED]");
        }

        @Test
        @DisplayName("Redacts database connection string passwords")
        void testRedactDatabaseConnectionUrl() {
            String dbUrl = "Connecting to postgresql://hyrr_admin:SuperSecretPass123!@db-prod.internal:5432/hyrrapp";
            String sanitized = redactor.redact(dbUrl);

            assertThat(sanitized).doesNotContain("SuperSecretPass123!");
            assertThat(sanitized).contains("postgresql://hyrr_admin:[REDACTED]@db-prod.internal:5432/hyrrapp");
        }

        @Test
        @DisplayName("Redacts credit card PANs and US SSN formats")
        void testRedactCreditCardAndSsn() {
            String text = "Customer paid using 4111 2222 3333 4444 and tax ref 123-45-6789";
            String sanitized = redactor.redact(text);

            assertThat(sanitized).doesNotContain("4111 2222 3333 4444");
            assertThat(sanitized).doesNotContain("123-45-6789");
            assertThat(sanitized).contains("[REDACTED]");
        }

        @Test
        @DisplayName("Redacts sensitive fields in JSON payloads recursively")
        void testRedactJsonPayload() {
            String json = """
                    {
                      "event": "payment.captured",
                      "accountId": "ACC-100",
                      "card_number": "4111111111111111",
                      "cvv": "123",
                      "secret": "top_secret_key",
                      "amount": 5000
                    }
                    """;

            String sanitized = redactor.redactJson(json);

            assertThat(sanitized).doesNotContain("4111111111111111");
            assertThat(sanitized).doesNotContain("123");
            assertThat(sanitized).doesNotContain("top_secret_key");
            assertThat(sanitized).contains("\"accountId\":\"ACC-100\"");
            assertThat(sanitized).contains("\"amount\":5000");
        }

        @Test
        @DisplayName("Masks email address safely preserving domain structure")
        void testMaskEmail() {
            String email = "sarah.connor@cyberdyne.com";
            String masked = redactor.maskEmail(email);

            assertThat(masked).isEqualTo("s••••r@cyberdyne.com");
            assertThat(masked).doesNotContain("connor");
        }

        @Test
        @DisplayName("Partially masks key IDs and identifiers for operator visibility")
        void testMaskPartial() {
            String keyId = "rzp_live_abcdef123456";
            String masked = redactor.maskPartial(keyId, 4);

            assertThat(masked).isEqualTo("••••••••3456");
            assertThat(masked).doesNotContain("abcdef");
        }

        @Test
        @DisplayName("Formats exception messages safely removing raw credentials")
        void testSafeExceptionMessage() {
            Exception ex = new RuntimeException("Failed connecting to redis://default:SuperSecretRedisPass@cache:6379");
            String safeMsg = redactor.safeExceptionMessage(ex);

            assertThat(safeMsg).doesNotContain("SuperSecretRedisPass");
            assertThat(safeMsg).contains("[REDACTED]");
        }
    }

    // =========================================================================
    // 5. INVOICE DOCUMENT & TEMPORARY FILE PROTECTION TESTS
    // =========================================================================
    @Nested
    @DisplayName("5. Invoice Document Security & Temporary File Protection")
    class DocumentSecurityTests {

        @TempDir
        Path tempDir;

        private LocalFileSystemInvoiceStorageService storageService;

        @BeforeEach
        void setUp() {
            storageService = new LocalFileSystemInvoiceStorageService(tempDir.toString());
        }

        @Test
        @DisplayName("Rejects directory traversal attempts in storage references")
        void testDirectoryTraversalBlocked() {
            String maliciousRef = "../../etc/passwd";

            assertThatThrownBy(() -> storageService.retrieveDocument(maliciousRef))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Path traversal prohibited");
        }

        @Test
        @DisplayName("Rejects null byte injection in storage references")
        void testNullByteBlocked() {
            String maliciousRef = "invoices/2026/11/INV-100\0.pdf";

            assertThatThrownBy(() -> storageService.retrieveDocument(maliciousRef))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Null byte detected");
        }

        @Test
        @DisplayName("Successfully cleans up orphaned temporary invoice files older than retention threshold")
        void testCleanupOrphanedTempFiles() throws IOException {
            Path tempInvoice1 = Files.createTempFile(tempDir, "inv-write-", ".tmp");
            Path tempInvoice2 = Files.createTempFile(tempDir, "inv-write-", ".tmp");
            java.nio.file.attribute.FileTime oldTime = java.nio.file.attribute.FileTime.from(
                    java.time.Instant.now().minusSeconds(5));
            Files.setLastModifiedTime(tempInvoice1, oldTime);
            Files.setLastModifiedTime(tempInvoice2, oldTime);

            assertThat(Files.exists(tempInvoice1)).isTrue();
            assertThat(Files.exists(tempInvoice2)).isTrue();

            BillingDataRetentionServiceImpl retentionService = new BillingDataRetentionServiceImpl(
                    mock(BillingIdempotencyRepository.class),
                    mock(BillingWebhookEventRepository.class),
                    mock(BillingAuditTrailService.class)
            );

            // Clean up files older than 0 seconds (immediate threshold for test)
            int deleted = retentionService.cleanupOrphanedTempFiles(tempDir, Duration.ZERO);

            assertThat(deleted).isGreaterThanOrEqualTo(2);
            assertThat(Files.exists(tempInvoice1)).isFalse();
            assertThat(Files.exists(tempInvoice2)).isFalse();
        }
    }

    // =========================================================================
    // 6. DATA RETENTION & MINIMIZATION TESTS
    // =========================================================================
    @Nested
    @DisplayName("6. Automated Data Retention & Payload Minimization")
    class DataRetentionTests {

        @Mock
        private BillingIdempotencyRepository idempotencyRepository;
        @Mock
        private BillingWebhookEventRepository webhookEventRepository;
        @Mock
        private BillingAuditTrailService auditTrailService;

        private BillingDataRetentionServiceImpl retentionService;

        @BeforeEach
        void setUp() {
            retentionService = new BillingDataRetentionServiceImpl(
                    idempotencyRepository,
                    webhookEventRepository,
                    auditTrailService
            );
        }

        @Test
        @DisplayName("Purges expired terminal idempotency records safely in batch")
        void testPurgeExpiredIdempotencyRecords() {
            LocalDateTime cutoff = LocalDateTime.now();

            BillingIdempotencyEntity e1 = BillingIdempotencyEntity.builder().id(1L).build();
            BillingIdempotencyEntity e2 = BillingIdempotencyEntity.builder().id(2L).build();

            when(idempotencyRepository.findExpiredRecordsForCleanup(cutoff))
                    .thenReturn(List.of(e1, e2));

            int purged = retentionService.purgeExpiredIdempotencyRecords(cutoff);

            assertThat(purged).isEqualTo(2);
            verify(idempotencyRepository).deleteAllInBatch(List.of(e1, e2));
        }

        @Test
        @DisplayName("Minimizes stale processed webhook payloads while preserving event records")
        void testRedactStaleWebhookPayloads() {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(90);

            BillingWebhookEventEntity ev1 = BillingWebhookEventEntity.builder()
                    .eventId("wh_evt_01")
                    .status(WebhookProcessingStatus.PROCESSED)
                    .rawPayload("{\"card\":\"4111111111111111\",\"amount\":1000}")
                    .build();

            when(webhookEventRepository.findEligibleForPayloadPurge(eq(WebhookProcessingStatus.PROCESSED), eq(cutoff), any()))
                    .thenReturn(List.of(ev1));

            int redacted = retentionService.redactStaleWebhookPayloads(cutoff, 100);

            assertThat(redacted).isEqualTo(1);
            assertThat(ev1.getRawPayload()).contains("PURGED_AFTER_RETENTION_PERIOD");
            assertThat(ev1.getPayloadPurgedAt()).isNotNull();

            verify(webhookEventRepository).saveAllAndFlush(any());
        }
    }
}

