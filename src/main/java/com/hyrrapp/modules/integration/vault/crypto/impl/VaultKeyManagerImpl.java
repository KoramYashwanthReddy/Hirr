package com.hyrrapp.modules.integration.vault.crypto.impl;

import com.hyrrapp.modules.integration.vault.crypto.VaultKeyManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Production-ready VaultKeyManager supporting runtime key configuration and multi-version rotation.
 * Keys are loaded from protected environment/property configuration and never stored in the database.
 */
@Slf4j
@Component
public class VaultKeyManagerImpl implements VaultKeyManager {

    private final String configuredKey;
    private final String configuredKeyVersion;
    private final String legacyKeysConfig;

    private final Map<String, byte[]> keys = new HashMap<>();
    private String activeKeyVersion;

    public VaultKeyManagerImpl(
            @Value("${hyrrapp.integration.vault.master-key:${hyrrapp.jwt.secret}}") String masterKey,
            @Value("${hyrrapp.integration.vault.active-key-version:v1}") String activeKeyVersion,
            @Value("${hyrrapp.integration.vault.legacy-keys:}") String legacyKeysConfig) {
        this.configuredKey = masterKey;
        this.configuredKeyVersion = activeKeyVersion != null ? activeKeyVersion.trim() : "v1";
        this.legacyKeysConfig = legacyKeysConfig;
    }

    @PostConstruct
    public void init() {
        if (configuredKey == null || configuredKey.isBlank()) {
            throw new IllegalStateException("CRITICAL SECURITY ERROR: Vault master encryption key is missing or blank!");
        }

        // Derive 256-bit (32 byte) key using SHA-256 KDF
        byte[] activeBytes = deriveKey(configuredKey);
        this.activeKeyVersion = configuredKeyVersion;
        keys.put(activeKeyVersion, activeBytes);

        // Parse optional legacy keys for rotation: format "v0:secret0,v0.1:secret01"
        if (legacyKeysConfig != null && !legacyKeysConfig.isBlank()) {
            String[] pairs = legacyKeysConfig.split(",");
            for (String pair : pairs) {
                String[] parts = pair.split(":", 2);
                if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                    String ver = parts[0].trim();
                    byte[] kBytes = deriveKey(parts[1].trim());
                    keys.put(ver, kBytes);
                    log.info("Registered legacy vault decryption key version: {}", ver);
                }
            }
        }

        log.info("VaultKeyManager initialized successfully. Active key version: '{}', total registered keys: {}",
                activeKeyVersion, keys.size());
    }

    @Override
    public String getActiveKeyVersion() {
        return activeKeyVersion;
    }

    @Override
    public byte[] getKey(String keyVersion) {
        if (keyVersion == null || !keys.containsKey(keyVersion)) {
            throw new IllegalArgumentException("Unknown or unsupported vault encryption key version: " + keyVersion);
        }
        return keys.get(keyVersion);
    }

    @Override
    public boolean hasKey(String keyVersion) {
        return keyVersion != null && keys.containsKey(keyVersion);
    }

    public synchronized void registerKey(String version, byte[] keyBytes) {
        if (version == null || keyBytes == null || keyBytes.length != 32) {
            throw new IllegalArgumentException("Invalid key version or 32-byte key material");
        }
        keys.put(version, keyBytes);
    }

    private byte[] deriveKey(String secret) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return sha256.digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to derive 256-bit AES vault key: " + e.getMessage(), e);
        }
    }
}
