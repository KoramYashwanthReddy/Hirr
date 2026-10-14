package com.hyrrapp.modules.integration.vault.crypto.impl;

import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.integration.vault.crypto.VaultKeyManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

/**
 * Enterprise-grade AES-256-GCM encryption service.
 * Enforces 128-bit authentication tag, 96-bit (12-byte) unpredictable IV per operation,
 * and contextual Associated Authenticated Data (AAD) binding to prevent record-swapping attacks.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VaultEncryptionServiceImpl implements VaultEncryptionService {

    public static final String ALGORITHM = "AES/GCM/NoPadding";
    public static final int TAG_LENGTH_BITS = 128;
    public static final int IV_LENGTH_BYTES = 12;

    private final VaultKeyManager keyManager;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    public EncryptedPayload encrypt(String plainText, String associatedData) {
        if (plainText == null) {
            return null;
        }

        try {
            String activeKeyVersion = keyManager.getActiveKeyVersion();
            byte[] keyBytes = keyManager.getKey(activeKeyVersion);
            SecretKey secretKey = new SecretKeySpec(keyBytes, "AES");

            byte[] iv = new byte[IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);

            if (associatedData != null && !associatedData.isBlank()) {
                cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            }

            byte[] cipherTextBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            String base64CipherText = Base64.getEncoder().encodeToString(cipherTextBytes);
            String base64Nonce = Base64.getEncoder().encodeToString(iv);

            return new EncryptedPayload(base64CipherText, base64Nonce, activeKeyVersion, ALGORITHM);
        } catch (Exception ex) {
            log.error("Failed to encrypt vault credential material: {}", ex.getClass().getSimpleName());
            throw new SecurityException("Cryptographic encryption failure in credential vault", ex);
        }
    }

    @Override
    public String decrypt(EncryptedPayload encryptedPayload, String associatedData) {
        Objects.requireNonNull(encryptedPayload, "EncryptedPayload cannot be null");
        Objects.requireNonNull(encryptedPayload.cipherText(), "Cipher text cannot be null");
        Objects.requireNonNull(encryptedPayload.nonce(), "Nonce cannot be null");

        try {
            String keyVersion = encryptedPayload.keyVersion();
            byte[] keyBytes = keyManager.getKey(keyVersion);
            SecretKey secretKey = new SecretKeySpec(keyBytes, "AES");

            byte[] iv = Base64.getDecoder().decode(encryptedPayload.nonce());
            byte[] cipherBytes = Base64.getDecoder().decode(encryptedPayload.cipherText());

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

            if (associatedData != null && !associatedData.isBlank()) {
                cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            }

            byte[] plainTextBytes = cipher.doFinal(cipherBytes);
            return new String(plainTextBytes, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            log.error("Decryption failed for key version '{}': {}",
                    encryptedPayload.keyVersion(), ex.getClass().getSimpleName());
            throw new SecurityException("Failed to decrypt vault credential: authentication verification failed or record tampered", ex);
        }
    }

    @Override
    public EncryptedPayload reEncrypt(EncryptedPayload existingPayload, String associatedData) {
        String plainText = decrypt(existingPayload, associatedData);
        return encrypt(plainText, associatedData);
    }
}
