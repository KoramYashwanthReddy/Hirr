package com.hyrrapp.modules.integration.vault.crypto;

/**
 * Service providing authenticated AES-256-GCM encryption and decryption
 * with cryptographically secure random nonces and Associated Authenticated Data (AAD).
 */
public interface VaultEncryptionService {

    /**
     * Encrypts plain-text sensitive data using AES-256-GCM under the active key version.
     *
     * @param plainText sensitive string
     * @param associatedData authenticated additional data binding (e.g., instanceKey or instanceId)
     * @return EncryptedPayload containing base64 ciphertext, base64 IV/nonce, key version, and algorithm
     */
    EncryptedPayload encrypt(String plainText, String associatedData);

    /**
     * Decrypts an encrypted payload using AES-256-GCM verifying the authentication tag and AAD.
     *
     * @param encryptedPayload cipher payload
     * @param associatedData authenticated additional data that was bound during encryption
     * @return decrypted plain-text string
     */
    String decrypt(EncryptedPayload encryptedPayload, String associatedData);

    /**
     * Re-encrypts an existing payload under the latest active key version.
     *
     * @param existingPayload current encrypted payload
     * @param associatedData authenticated additional data
     * @return new encrypted payload under the active key version
     */
    EncryptedPayload reEncrypt(EncryptedPayload existingPayload, String associatedData);
}
