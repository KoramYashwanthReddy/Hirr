package com.hyrrapp.modules.billing.security.protection;

import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.SecretRotationHistoryEntity;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.SecretRotationHistoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
public class SecretRotationServiceImpl implements SecretRotationService {

    private final BillingSettingRepository settingRepository;
    private final SecretRotationHistoryRepository rotationRepository;
    private final SecretValidationService validationService;
    private final DataProtectionEncryptionService encryptionService;
    private final BillingAuditTrailService auditTrailService;
    private final SensitiveDataRedactor redactor;

    public SecretRotationServiceImpl(
            BillingSettingRepository settingRepository,
            SecretRotationHistoryRepository rotationRepository,
            SecretValidationService validationService,
            DataProtectionEncryptionService encryptionService,
            BillingAuditTrailService auditTrailService,
            SensitiveDataRedactor redactor) {
        this.settingRepository = settingRepository;
        this.rotationRepository = rotationRepository;
        this.validationService = validationService;
        this.encryptionService = encryptionService;
        this.auditTrailService = auditTrailService;
        this.redactor = redactor;
    }

    @Override
    @Transactional
    public SecretRotationResultDto rotateSecret(SecretRotationRequest request, String actorEmail) {
        if (request == null || request.getSecretKey() == null || request.getSecretKey().isBlank()) {
            throw new IllegalArgumentException("Secret key must be specified for rotation.");
        }

        String key = request.getSecretKey().trim();
        String newVal = request.getNewSecretValue();

        if (newVal == null || newVal.isBlank() || "••••••••".equals(newVal)) {
            throw new IllegalArgumentException("New secret value cannot be empty or masked placeholder.");
        }

        // Validate candidate value
        SecretValidationStatus valStatus = validationService.validateSecret(key, newVal);
        if (valStatus == SecretValidationStatus.WEAK_DEFAULT_REJECTED) {
            throw new IllegalArgumentException("Rejected rotation: new secret matches a known weak or predictable default.");
        }
        if (valStatus == SecretValidationStatus.INVALID) {
            throw new IllegalArgumentException("Rejected rotation: new secret does not satisfy minimum length or entropy requirements.");
        }

        String activeKeyVersion = encryptionService.getActiveKeyVersion();
        String encryptedValue = encryptionService.encrypt(newVal, key);

        // Update database setting
        BillingSettingEntity setting = settingRepository.findBySettingKey(key)
                .orElse(BillingSettingEntity.builder()
                        .settingKey(key)
                        .category(key.startsWith("razorpay") ? "PAYMENT" : "SECURITY")
                        .isSecret(true)
                        .build());

        setting.setSettingValue(encryptedValue);
        setting.setIsSecret(true);
        setting.setIsEncrypted(true);
        setting.setKeyVersion(activeKeyVersion);
        setting.setUpdatedBy(actorEmail);
        settingRepository.save(setting);

        // Record rotation history
        SecretRotationHistoryEntity history = SecretRotationHistoryEntity.builder()
                .secretKey(key)
                .category(setting.getCategory())
                .keyVersion(activeKeyVersion)
                .rotatedBy(actorEmail)
                .rotationStatus("SUCCESS")
                .reason(request.getReason() != null ? redactor.redact(request.getReason()) : "Routine rotation")
                .createdAt(LocalDateTime.now())
                .build();
        rotationRepository.save(history);

        // Audit the security event with safe redacted metadata
        String safeHint = redactor.maskPartial(newVal, 4);
        auditTrailService.recordSecurityEvent(
                "SECRET_ROTATED",
                "CONFIGURATION_SECRET",
                key,
                com.hyrrapp.modules.billing.audit.AuditActionOutcome.SUCCESS,
                "HIGH",
                "Rotated secret for key: " + key + " under AES-256-GCM. Hint: " + safeHint,
                request.getReason() != null ? redactor.redact(request.getReason()) : "Routine rotation",
                "127.0.0.1",
                java.util.UUID.randomUUID().toString()
        );

        log.info("SECRET_ROTATION_SUCCESS: Secret key '{}' rotated by '{}' under key version '{}'", key, actorEmail, activeKeyVersion);

        return SecretRotationResultDto.builder()
                .secretKey(key)
                .status(SecretValidationStatus.VALID)
                .keyVersion(activeKeyVersion)
                .maskedHint(safeHint)
                .rotatedBy(actorEmail)
                .rotatedAt(history.getCreatedAt())
                .message("Secret successfully rotated and encrypted at rest with AES-256-GCM.")
                .build();
    }
}
