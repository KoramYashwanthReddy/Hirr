package com.hyrrapp.modules.billing.security.protection;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Enterprise JPA AttributeConverter providing transparent AES-256-GCM encryption at rest
 * for sensitive PII, tax identifiers, and confidential billing columns in PostgreSQL.
 * Automatically handles conversion during persistence and deserialization, while
 * preserving backward-compatibility for unencrypted legacy rows.
 */
@Slf4j
@Component
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private static DataProtectionEncryptionService staticEncryptionService;

    private final DataProtectionEncryptionService encryptionService;

    @Autowired
    public EncryptedStringConverter(DataProtectionEncryptionService encryptionService) {
        this.encryptionService = encryptionService;
        staticEncryptionService = encryptionService;
    }

    public EncryptedStringConverter() {
        this.encryptionService = staticEncryptionService;
    }

    public static void setStaticEncryptionService(DataProtectionEncryptionService service) {
        staticEncryptionService = service;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || attribute.isBlank()) {
            return attribute;
        }

        DataProtectionEncryptionService svc = getService();
        if (svc == null) {
            log.warn("DataProtectionEncryptionService not initialized; persisting attribute without encryption");
            return attribute;
        }

        if (svc.isEncrypted(attribute)) {
            return attribute;
        }

        return svc.encrypt(attribute, "FIELD_ENCRYPTION");
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return dbData;
        }

        DataProtectionEncryptionService svc = getService();
        if (svc == null) {
            return dbData;
        }

        if (!svc.isEncrypted(dbData)) {
            // Backward-compatibility: unencrypted legacy rows are returned as plaintext
            return dbData;
        }

        return svc.decrypt(dbData, "FIELD_ENCRYPTION");
    }

    private DataProtectionEncryptionService getService() {
        return encryptionService != null ? encryptionService : staticEncryptionService;
    }
}

