package com.hyrrapp.modules.integration.vault.crypto;

/**
 * Result of encrypting a credential payload.
 */
public record EncryptedPayload(
        String cipherText,
        String nonce,
        String keyVersion,
        String algorithm
) {
}
