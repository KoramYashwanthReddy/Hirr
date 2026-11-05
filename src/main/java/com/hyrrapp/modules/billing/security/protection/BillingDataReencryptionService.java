package com.hyrrapp.modules.billing.security.protection;

/**
 * Service orchestrating bounded batch re-encryption of historical database records
 * when cryptographic keys are rotated to a new key version.
 */
public interface BillingDataReencryptionService {

    /**
     * Re-encrypts encrypted configuration settings to the specified target key version.
     *
     * @param targetKeyVersion new key version identifier
     * @param batchSize maximum records to re-encrypt per batch
     * @return count of successfully re-encrypted records
     */
    int reencryptBillingSettings(String targetKeyVersion, int batchSize);

    /**
     * Re-encrypts encrypted billing account PII (addresses, tax IDs) to target key version.
     *
     * @param targetKeyVersion new key version identifier
     * @param batchSize maximum records to re-encrypt per batch
     * @return count of successfully re-encrypted accounts
     */
    int reencryptBillingAccounts(String targetKeyVersion, int batchSize);
}

