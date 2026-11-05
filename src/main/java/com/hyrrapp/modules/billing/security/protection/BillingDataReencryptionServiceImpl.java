package com.hyrrapp.modules.billing.security.protection;

import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Production implementation of BillingDataReencryptionService.
 * Executes bounded batch re-encryption of configuration settings and billing account PII.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillingDataReencryptionServiceImpl implements BillingDataReencryptionService {

    private final BillingSettingRepository settingRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final DataProtectionEncryptionService encryptionService;
    private final BillingAuditTrailService auditTrailService;

    @Override
    @Transactional
    public int reencryptBillingSettings(String targetKeyVersion, int batchSize) {
        if (targetKeyVersion == null || targetKeyVersion.isBlank()) {
            throw new IllegalArgumentException("Target key version must not be blank");
        }

        int effectiveBatch = batchSize > 0 ? Math.min(batchSize, 500) : 100;
        List<BillingSettingEntity> settings = settingRepository.findSettingsNeedingReencryption(
                targetKeyVersion,
                PageRequest.of(0, effectiveBatch)
        );

        if (settings.isEmpty()) {
            return 0;
        }

        int reencrypted = 0;
        for (BillingSettingEntity s : settings) {
            try {
                String oldEnvelope = s.getSettingValue();
                if (oldEnvelope != null && !oldEnvelope.isBlank()) {
                    String newEnvelope = encryptionService.reencrypt(oldEnvelope, s.getSettingKey());
                    s.setSettingValue(newEnvelope);
                    s.setKeyVersion(targetKeyVersion);
                    s.setIsEncrypted(true);
                    s.setIsSecret(true);
                    reencrypted++;
                }
            } catch (Exception ex) {
                log.error("Failed to re-encrypt setting [{}] to key version [{}]: {}", s.getSettingKey(), targetKeyVersion, ex.getMessage());
            }
        }

        settingRepository.saveAllAndFlush(settings);
        log.info("BillingDataReencryption: Successfully re-encrypted {} configuration settings to key version [{}]", reencrypted, targetKeyVersion);

        if (auditTrailService != null && reencrypted > 0) {
            try {
                auditTrailService.recordSecurityEvent(
                        "SETTINGS_KEY_ROTATION_REENCRYPT",
                        "BILLING_SETTINGS",
                        "KEY_VERSION_" + targetKeyVersion + "_COUNT_" + reencrypted,
                        com.hyrrapp.modules.billing.audit.AuditActionOutcome.SUCCESS,
                        "HIGH",
                        "Re-encrypted " + reencrypted + " configuration settings to key version " + targetKeyVersion,
                        "Key rotation maintenance",
                        "SYSTEM",
                        java.util.UUID.randomUUID().toString()
                );
            } catch (Exception ex) {
                log.warn("Failed to audit settings re-encryption: {}", ex.getMessage());
            }
        }

        return reencrypted;
    }

    @Override
    @Transactional
    public int reencryptBillingAccounts(String targetKeyVersion, int batchSize) {
        if (targetKeyVersion == null || targetKeyVersion.isBlank()) {
            throw new IllegalArgumentException("Target key version must not be blank");
        }

        int effectiveBatch = batchSize > 0 ? Math.min(batchSize, 500) : 100;
        Page<BillingAccountEntity> page = billingAccountRepository.findAll(PageRequest.of(0, effectiveBatch));
        if (page.isEmpty()) {
            return 0;
        }

        int reencrypted = 0;
        for (BillingAccountEntity acc : page.getContent()) {
            boolean modified = false;

            // Re-encrypt billingAddress if present
            if (acc.getBillingAddress() != null && !acc.getBillingAddress().isBlank()) {
                // Since converter auto-decrypts on read, re-saving under new active key will re-encrypt with target key
                modified = true;
            }

            // Re-encrypt taxId if present
            if (acc.getTaxId() != null && !acc.getTaxId().isBlank()) {
                modified = true;
            }

            // Re-encrypt billingPhone if present
            if (acc.getBillingPhone() != null && !acc.getBillingPhone().isBlank()) {
                modified = true;
            }

            if (modified) {
                acc.setUpdatedBy("KEY_ROTATION_" + targetKeyVersion);
                reencrypted++;
            }
        }

        billingAccountRepository.saveAllAndFlush(page.getContent());
        log.info("BillingDataReencryption: Processed and saved {} billing accounts under active key version [{}]", reencrypted, targetKeyVersion);

        return reencrypted;
    }
}

