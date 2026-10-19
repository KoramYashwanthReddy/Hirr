package com.hyrrapp.modules.billing.security.protection;

import java.util.List;

public interface SecretValidationService {

    /**
     * Executes a full system secrets validation sweep and returns a readiness report.
     */
    SecretValidationReportDto validateAllSecrets();

    /**
     * Returns the inventory of tracked system secrets with safe metadata (zero raw secrets).
     */
    List<SecretInventoryItemDto> getSecretInventory();

    /**
     * Validates a candidate secret value for a given configuration key before saving or rotation.
     *
     * @param key configuration/setting key
     * @param value candidate plaintext secret value
     * @return validation status
     */
    SecretValidationStatus validateSecret(String key, String value);

    /**
     * Checks whether a candidate secret matches a known predictable default.
     */
    boolean isWeakDefault(String value);
}
