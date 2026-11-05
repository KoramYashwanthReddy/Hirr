package com.hyrrapp.modules.billing.security.protection;

import java.util.Set;

/**
 * Service providing enterprise-grade authenticated AES-256-GCM encryption at rest
 * for sensitive configuration values, tokens, PII, and billing credentials.
 * Supports multi-version keyrings, cryptographic envelopes, and zero-downtime key rotation.
 */
public interface DataProtectionEncryptionService {

    /**
     * Encrypts plaintext sensitive data using AES-256-GCM and returns a versioned envelope string.
     * Format: ENC:{version}:{ivBase64}:{ciphertextBase64}
     *
     * @param plainText sensitive string
     * @param associatedData authenticated additional data binding (e.g. setting key or field name)
     * @return versioned encrypted envelope string
     */
    String encrypt(String plainText, String associatedData);

    /**
     * Decrypts an encrypted envelope string verifying the authentication tag and AAD.
     * If input is not an encrypted envelope (e.g. legacy plaintext), returns input as-is for backward compatibility.
     *
     * @param envelopeOrPlainText encrypted envelope or legacy plaintext
     * @param associatedData authenticated additional data that was bound during encryption
     * @return decrypted plaintext
     * @throws SecurityException if authentication tag or AAD verification fails
     */
    String decrypt(String envelopeOrPlainText, String associatedData);

    /**
     * Checks if the given value is an encrypted envelope.
     */
    boolean isEncrypted(String value);

    /**
     * Active master key version used for new encryption operations.
     */
    String getActiveKeyVersion();

    /**
     * Re-encrypts an existing envelope using the current active master key.
     * Useful during key rotation to migrate historical records from older key versions.
     *
     * @param envelopeOrPlainText envelope to re-encrypt
     * @param associatedData authenticated additional data
     * @return new envelope encrypted under the active key
     */
    String reencrypt(String envelopeOrPlainText, String associatedData);

    /**
     * Dynamically registers a key version into the keyring and optionally sets it active.
     *
     * @param keyVersion identifier (e.g. "v1", "v2")
     * @param rawKeyMaterial raw key string or passphrase
     * @param setActive whether this key should become the active key for subsequent encryptions
     */
    void registerKey(String keyVersion, String rawKeyMaterial, boolean setActive);

    /**
     * Returns all currently loaded key version identifiers in the keyring.
     */
    Set<String> getConfiguredKeyVersions();
}
