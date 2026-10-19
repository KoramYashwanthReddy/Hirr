package com.hyrrapp.modules.billing.security.protection;

import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.SecretRotationHistoryEntity;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.SecretRotationHistoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class SecretValidationServiceImpl implements SecretValidationService {

    private static final Set<String> WEAK_DEFAULTS = Set.of(
            "secret", "jwt_secret", "changeme", "password", "password123",
            "123456", "12345678", "admin", "admin123", "default", "test", "demo",
            "root", "guest", "mockkey12345"
    );

    private final Environment environment;
    private final BillingSettingRepository settingRepository;
    private final SecretRotationHistoryRepository rotationRepository;
    private final DataProtectionEncryptionService encryptionService;

    public SecretValidationServiceImpl(
            Environment environment,
            BillingSettingRepository settingRepository,
            SecretRotationHistoryRepository rotationRepository,
            DataProtectionEncryptionService encryptionService) {
        this.environment = environment;
        this.settingRepository = settingRepository;
        this.rotationRepository = rotationRepository;
        this.encryptionService = encryptionService;
    }

    @Override
    public SecretValidationReportDto validateAllSecrets() {
        List<SecretInventoryItemDto> items = getSecretInventory();

        int valid = 0;
        int missing = 0;
        int weak = 0;
        int invalid = 0;

        for (SecretInventoryItemDto item : items) {
            switch (item.getStatus()) {
                case VALID, ROTATION_PENDING -> valid++;
                case MISSING_REQUIRED -> missing++;
                case WEAK_DEFAULT_REJECTED -> weak++;
                case INVALID -> invalid++;
            }
        }

        boolean ready = (missing == 0 && weak == 0 && invalid == 0);

        return SecretValidationReportDto.builder()
                .overallReady(ready)
                .totalSecrets(items.size())
                .validCount(valid)
                .missingRequiredCount(missing)
                .weakDefaultCount(weak)
                .invalidCount(invalid)
                .evaluationTimestamp(LocalDateTime.now())
                .items(items)
                .build();
    }

    @Override
    public List<SecretInventoryItemDto> getSecretInventory() {
        List<SecretInventoryItemDto> inventory = new ArrayList<>();

        // 1. JWT Secret
        inventory.add(inspectEnvironmentSecret(
                "hyrrapp.jwt.secret",
                "JWT_SECRET",
                SecretCategory.AUTHENTICATION,
                DataClassification.CRYPTOGRAPHIC_SECRET,
                true,
                "HmacSHA256",
                "v1",
                32
        ));

        // 2. Encryption Master Key
        inventory.add(inspectEnvironmentSecret(
                "hyrrapp.security.encryption.master-key",
                "HYRRAPP_MASTER_KEY",
                SecretCategory.ENCRYPTION,
                DataClassification.CRYPTOGRAPHIC_SECRET,
                true,
                "AES/GCM/NoPadding",
                encryptionService.getActiveKeyVersion(),
                32
        ));

        // 3. Database Password
        inventory.add(inspectEnvironmentSecret(
                "spring.datasource.password",
                "DB_PASSWORD",
                SecretCategory.DATABASE,
                DataClassification.AUTHENTICATION_CREDENTIAL,
                true,
                "PostgreSQL-SCRAM-SHA-256",
                "active",
                1
        ));

        // 4. Razorpay Key ID
        inventory.add(inspectSettingSecret(
                "razorpay_key_id",
                SecretCategory.PAYMENT_GATEWAY,
                DataClassification.AUTHENTICATION_CREDENTIAL,
                false,
                "API-Key-Format",
                false
        ));

        // 5. Razorpay Key Secret
        inventory.add(inspectSettingSecret(
                "razorpay_key_secret",
                SecretCategory.PAYMENT_GATEWAY,
                DataClassification.FINANCIALLY_SENSITIVE,
                false,
                "HMAC-SHA256",
                true
        ));

        // 6. Razorpay Webhook Secret
        inventory.add(inspectSettingSecret(
                "razorpay_webhook_secret",
                SecretCategory.PAYMENT_GATEWAY,
                DataClassification.FINANCIALLY_SENSITIVE,
                false,
                "HMAC-SHA256",
                true
        ));

        // 7. Mail Server Password
        inventory.add(inspectEnvironmentSecret(
                "spring.mail.password",
                "MAIL_PASSWORD",
                SecretCategory.COMMUNICATION,
                DataClassification.AUTHENTICATION_CREDENTIAL,
                false,
                "SMTP-AUTH",
                "active",
                1
        ));

        // 8. Redis Password
        inventory.add(inspectEnvironmentSecret(
                "spring.data.redis.password",
                "REDIS_PASSWORD",
                SecretCategory.DATABASE,
                DataClassification.AUTHENTICATION_CREDENTIAL,
                false,
                "Redis-AUTH",
                "active",
                1
        ));

        return inventory;
    }

    private SecretInventoryItemDto inspectEnvironmentSecret(
            String propKey,
            String envVarName,
            SecretCategory category,
            DataClassification classification,
            boolean required,
            String algorithm,
            String keyVersion,
            int minBytes) {

        String val = environment.getProperty(propKey);
        if (val == null || val.isBlank()) {
            val = System.getenv(envVarName);
        }

        boolean configured = val != null && !val.isBlank();
        SecretValidationStatus status;
        String hint;
        String message;

        if (!configured) {
            status = required ? SecretValidationStatus.MISSING_REQUIRED : SecretValidationStatus.VALID;
            hint = "NOT_CONFIGURED";
            message = required ? "Mandatory secret is not set in environment." : "Optional configuration not provided.";
        } else if (isWeakDefault(val)) {
            status = SecretValidationStatus.WEAK_DEFAULT_REJECTED;
            hint = "WEAK_DEFAULT (Length: " + val.length() + ")";
            message = "Rejecting predictable default secret. Change immediately for security.";
        } else if (val.getBytes(StandardCharsets.UTF_8).length < minBytes) {
            status = SecretValidationStatus.INVALID;
            hint = "INSUFFICIENT_ENTROPY (Bytes: " + val.getBytes(StandardCharsets.UTF_8).length + ")";
            message = "Secret does not meet minimum entropy threshold (" + minBytes + " bytes required).";
        } else {
            status = SecretValidationStatus.VALID;
            hint = "VALID (Length: " + val.length() + ")";
            message = "Secret configured and verified.";
        }

        return SecretInventoryItemDto.builder()
                .configKey(propKey)
                .category(category)
                .classification(classification)
                .required(required)
                .configured(configured)
                .status(status)
                .maskedHint(hint)
                .algorithm(algorithm)
                .keyVersion(keyVersion)
                .encryptedAtRest(false) // Environment / OS protected
                .lastRotatedAt(null)
                .safeMessage(message)
                .build();
    }

    private SecretInventoryItemDto inspectSettingSecret(
            String settingKey,
            SecretCategory category,
            DataClassification classification,
            boolean required,
            String algorithm,
            boolean shouldEncryptAtRest) {

        Optional<BillingSettingEntity> opt = settingRepository.findBySettingKey(settingKey);
        boolean configured = opt.isPresent() && opt.get().getSettingValue() != null && !opt.get().getSettingValue().isBlank();
        String rawVal = configured ? opt.get().getSettingValue() : "";

        boolean isEncrypted = encryptionService.isEncrypted(rawVal) || (opt.isPresent() && Boolean.TRUE.equals(opt.get().getIsEncrypted()));
        SecretValidationStatus status;
        String hint;
        String message;

        if (!configured) {
            status = required ? SecretValidationStatus.MISSING_REQUIRED : SecretValidationStatus.VALID;
            hint = "NOT_CONFIGURED";
            message = required ? "Required billing setting is missing." : "Optional gateway setting not configured.";
        } else {
            // Decrypt if encrypted to test content
            String plain = isEncrypted ? encryptionService.decrypt(rawVal, settingKey) : rawVal;
            if (isWeakDefault(plain)) {
                status = SecretValidationStatus.WEAK_DEFAULT_REJECTED;
                hint = "WEAK_DEFAULT";
                message = "Rejecting known mock/placeholder setting in production.";
            } else if (plain.length() < 8) {
                status = SecretValidationStatus.INVALID;
                hint = "TOO_SHORT (Length: " + plain.length() + ")";
                message = "Setting value too short.";
            } else {
                status = SecretValidationStatus.VALID;
                hint = isEncrypted ? "ENCRYPTED_AT_REST (AES-256-GCM)" : "PLAINTEXT_AT_REST (Rotate to encrypt)";
                message = isEncrypted ? "Secret encrypted at rest under AES-256-GCM." : "Secret stored in plaintext; encryption recommended.";
            }
        }

        LocalDateTime lastRotated = null;
        List<SecretRotationHistoryEntity> rotations = rotationRepository.findBySecretKeyOrderByCreatedAtDesc(settingKey);
        if (!rotations.isEmpty()) {
            lastRotated = rotations.get(0).getCreatedAt();
        } else if (opt.isPresent()) {
            lastRotated = opt.get().getUpdatedAt();
        }

        return SecretInventoryItemDto.builder()
                .configKey(settingKey)
                .category(category)
                .classification(classification)
                .required(required)
                .configured(configured)
                .status(status)
                .maskedHint(hint)
                .algorithm(algorithm)
                .keyVersion(opt.map(BillingSettingEntity::getKeyVersion).orElse("v1"))
                .encryptedAtRest(isEncrypted)
                .lastRotatedAt(lastRotated)
                .safeMessage(message)
                .build();
    }

    @Override
    public SecretValidationStatus validateSecret(String key, String value) {
        if (value == null || value.isBlank() || "••••••••".equals(value)) {
            return SecretValidationStatus.INVALID;
        }

        if (isWeakDefault(value)) {
            return SecretValidationStatus.WEAK_DEFAULT_REJECTED;
        }

        if (key != null && (key.contains("jwt") || key.contains("master-key"))) {
            if (value.getBytes(StandardCharsets.UTF_8).length < 32) {
                return SecretValidationStatus.INVALID;
            }
        } else if (value.length() < 8) {
            return SecretValidationStatus.INVALID;
        }

        return SecretValidationStatus.VALID;
    }

    @Override
    public boolean isWeakDefault(String value) {
        if (value == null) return false;
        String normalized = value.toLowerCase(Locale.ROOT).trim();
        if (WEAK_DEFAULTS.contains(normalized)) {
            return true;
        }
        return normalized.startsWith("rzp_test_mock") || normalized.equals("secret") || normalized.equals("password");
    }
}
