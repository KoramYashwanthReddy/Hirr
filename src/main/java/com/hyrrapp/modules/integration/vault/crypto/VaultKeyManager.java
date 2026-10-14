package com.hyrrapp.modules.integration.vault.crypto;

/**
 * Key Management Service for the integration credential vault.
 * Loads active and legacy encryption keys, verifies strength, and supports key rotation.
 */
public interface VaultKeyManager {

    /**
     * Retrieves the primary key version used for new encryptions.
     */
    String getActiveKeyVersion();

    /**
     * Resolves the 256-bit AES secret key bytes for the given key version.
     *
     * @param keyVersion version identifier (e.g., "v1")
     * @return 32-byte secret key material
     */
    byte[] getKey(String keyVersion);

    /**
     * Checks if a key version is recognized and supported for decryption.
     */
    boolean hasKey(String keyVersion);
}
