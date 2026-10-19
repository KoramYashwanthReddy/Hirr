package com.hyrrapp.modules.billing.security.protection;

/**
 * Service providing enterprise-grade authenticated AES-256-GCM encryption at rest
 * for sensitive configuration values, tokens, and billing credentials.
 */
public interface DataProtectionEncryptionService {

    /**
     * Encrypts plaintext sensitive data using AES-256-GCM and returns a versioned envelope string.
     * Format: ENC:v1:{ivBase64}:{ciphertextBase64}
     *
     * @param plainText sensitive string
     * @param associatedData authenticated additional data binding (e.g. setting key)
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
     * Active master key version.
     */
    String getActiveKeyVersion();
}
