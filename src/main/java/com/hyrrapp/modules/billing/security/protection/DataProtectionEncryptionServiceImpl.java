package com.hyrrapp.modules.billing.security.protection;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enterprise AES-256-GCM authenticated encryption service with multi-version keyring support.
 * Complies with FIPS-aligned cipher algorithms, per-operation cryptographically secure nonces,
 * authentication tag verification, and seamless key rotation.
 */
@Slf4j
@Service
public class DataProtectionEncryptionServiceImpl implements DataProtectionEncryptionService {

    public static final String ENVELOPE_PREFIX = "ENC:";
    public static final String LEGACY_V1_PREFIX = "ENC:v1:";
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final String DEFAULT_KEY_VERSION = "v1";

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, SecretKey> keyring = new ConcurrentHashMap<>();
    private volatile String activeKeyVersion = DEFAULT_KEY_VERSION;

    @org.springframework.beans.factory.annotation.Autowired
    public DataProtectionEncryptionServiceImpl(
            @Value("${hyrrapp.security.encryption.master-key:${hyrrapp.integration.vault.master-key:}}") String rawMasterKey,
            @Value("${hyrrapp.security.encryption.active-key-version:v1}") String configuredActiveVersion) {

        this.activeKeyVersion = (configuredActiveVersion != null && !configuredActiveVersion.isBlank())
                ? configuredActiveVersion.trim() : DEFAULT_KEY_VERSION;

        // Register default key in keyring under active version
        SecretKey initialKey = deriveAesKey(rawMasterKey);
        this.keyring.put(this.activeKeyVersion, initialKey);
        if (!DEFAULT_KEY_VERSION.equals(this.activeKeyVersion)) {
            // Also ensure v1 exists for backwards compatibility
            this.keyring.put(DEFAULT_KEY_VERSION, initialKey);
        }

        log.info("Initialized DataProtectionEncryptionService with active key version [{}] and [{}] configured keys in keyring",
                this.activeKeyVersion, this.keyring.size());
    }

    public DataProtectionEncryptionServiceImpl(String rawMasterKey) {
        this(rawMasterKey, DEFAULT_KEY_VERSION);
    }

    @Override
    public synchronized void registerKey(String keyVersion, String rawKeyMaterial, boolean setActive) {
        if (keyVersion == null || keyVersion.isBlank()) {
            throw new IllegalArgumentException("Key version cannot be null or blank");
        }
        if (rawKeyMaterial == null || rawKeyMaterial.isBlank()) {
            throw new IllegalArgumentException("Key material cannot be null or blank");
        }
        String normalizedVersion = keyVersion.trim();
        SecretKey derivedKey = deriveAesKey(rawKeyMaterial);
        this.keyring.put(normalizedVersion, derivedKey);

        if (setActive) {
            this.activeKeyVersion = normalizedVersion;
            log.info("Key version [{}] registered and set as ACTIVE encryption key", normalizedVersion);
        } else {
            log.info("Key version [{}] registered in keyring", normalizedVersion);
        }
    }

    @Override
    public Set<String> getConfiguredKeyVersions() {
        return Collections.unmodifiableSet(this.keyring.keySet());
    }

    private SecretKey deriveAesKey(String rawKey) {
        try {
            if (rawKey == null || rawKey.isBlank()) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.security.encryption.master-key]: "
                                + "A dedicated KMS/Vault-managed billing encryption key is required."
                );
            }
            byte[] keyMaterial = rawKey.trim().getBytes(StandardCharsets.UTF_8);
            if (keyMaterial.length < 32) {
                throw new IllegalStateException(
                        "CONFIGURATION REJECTED [hyrrapp.security.encryption.master-key]: "
                                + "Billing encryption key must contain at least 256 bits (32 bytes)."
                );
            }
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] derived256Bits = sha256.digest(keyMaterial);
            return new SecretKeySpec(derived256Bits, "AES");
        } catch (IllegalStateException configurationFailure) {
            throw configurationFailure;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize AES-256 master encryption key", e);
        }
    }

    @Override
    public String encrypt(String plainText, String associatedData) {
        if (plainText == null || plainText.isBlank()) {
            return plainText;
        }

        String currentVersion = this.activeKeyVersion;
        SecretKey key = this.keyring.get(currentVersion);
        if (key == null) {
            throw new IllegalStateException("Active encryption key not found in keyring for version: " + currentVersion);
        }

        try {
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, spec);

            if (associatedData != null && !associatedData.isBlank()) {
                cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            }

            byte[] cipherTextWithTag = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            String ivBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(iv);
            String ctBase64 = Base64.getUrlEncoder().withoutPadding().encodeToString(cipherTextWithTag);

            return ENVELOPE_PREFIX + currentVersion + ":" + ivBase64 + ":" + ctBase64;
        } catch (Exception e) {
            log.error("Failed to perform AES-256-GCM encryption", e);
            throw new SecurityException("Data protection encryption failure: " + e.getMessage(), e);
        }
    }

    @Override
    public String decrypt(String envelopeOrPlainText, String associatedData) {
        if (envelopeOrPlainText == null || envelopeOrPlainText.isBlank()) {
            return envelopeOrPlainText;
        }

        // Backward compatibility: if not an encrypted envelope, return plaintext as-is
        if (!isEncrypted(envelopeOrPlainText)) {
            return envelopeOrPlainText;
        }

        try {
            String payload = envelopeOrPlainText.substring(ENVELOPE_PREFIX.length());
            String[] parts = payload.split(":");

            String keyVersion;
            byte[] iv;
            byte[] cipherTextWithTag;

            if (parts.length == 3) {
                keyVersion = parts[0];
                iv = Base64.getUrlDecoder().decode(parts[1]);
                cipherTextWithTag = Base64.getUrlDecoder().decode(parts[2]);
            } else if (parts.length == 2) {
                // Support legacy format ENC:v1:{iv}:{ct} where prefix was parsed differently
                keyVersion = DEFAULT_KEY_VERSION;
                iv = Base64.getUrlDecoder().decode(parts[0]);
                cipherTextWithTag = Base64.getUrlDecoder().decode(parts[1]);
            } else {
                throw new IllegalArgumentException("Invalid encrypted envelope format");
            }

            SecretKey key = this.keyring.get(keyVersion);
            if (key == null) {
                log.error("Decryption failed: Unknown or unconfigured encryption key version [{}]", keyVersion);
                throw new SecurityException("Unknown or unconfigured encryption key version: " + keyVersion);
            }

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, spec);

            if (associatedData != null && !associatedData.isBlank()) {
                cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            }

            byte[] plainBytes = cipher.doFinal(cipherTextWithTag);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            log.error("Failed to decrypt envelope or verify authentication tag", e);
            throw new SecurityException("Decryption authentication tag verification failed. Ciphertext may have been altered or corrupted.", e);
        }
    }

    @Override
    public String reencrypt(String envelopeOrPlainText, String associatedData) {
        if (envelopeOrPlainText == null || envelopeOrPlainText.isBlank()) {
            return envelopeOrPlainText;
        }

        String decryptedPlain = decrypt(envelopeOrPlainText, associatedData);
        return encrypt(decryptedPlain, associatedData);
    }

    @Override
    public boolean isEncrypted(String value) {
        return value != null && value.startsWith(ENVELOPE_PREFIX);
    }

    @Override
    public String getActiveKeyVersion() {
        return activeKeyVersion;
    }
}
