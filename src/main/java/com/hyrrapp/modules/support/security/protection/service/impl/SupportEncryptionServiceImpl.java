package com.hyrrapp.modules.support.security.protection.service.impl;

import com.hyrrapp.modules.support.security.protection.dto.*;
import com.hyrrapp.modules.support.security.protection.entity.SupportEncryptionKeyEntity;
import com.hyrrapp.modules.support.security.protection.entity.SupportKeyRotationHistoryEntity;
import com.hyrrapp.modules.support.security.protection.repository.SupportEncryptionKeyRepository;
import com.hyrrapp.modules.support.security.protection.repository.SupportKeyRotationHistoryRepository;
import com.hyrrapp.modules.support.security.protection.service.SupportEncryptionService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportEncryptionServiceImpl implements SupportEncryptionService {

    private final SupportEncryptionKeyRepository keyRepository;
    private final SupportKeyRotationHistoryRepository rotationRepository;

    @Value("${hyrrapp.security.encryption.master-key:}")
    private String masterKeyConfig;

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_NONCE_LENGTH_BYTES = 12;
    private static final String DEFAULT_PURPOSE = "APPLICATION_DATA_ENCRYPTION";

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, SecretKey> inMemoryKeyMap = new ConcurrentHashMap<>();
    private volatile String activeKeyIdentifier = "key-aes-gcm-2026-v1";

    @PostConstruct
    public void init() {
        byte[] defaultKeyBytes = resolveKeyBytes(masterKeyConfig);
        SecretKey initialKey = new SecretKeySpec(defaultKeyBytes, "AES");
        inMemoryKeyMap.put(activeKeyIdentifier, initialKey);

        // Ensure baseline DB metadata exists
        try {
            if (keyRepository.findByKeyIdentifier(activeKeyIdentifier).isEmpty()) {
                String checksum = computeSha256Hex(defaultKeyBytes);
                SupportEncryptionKeyEntity entity = SupportEncryptionKeyEntity.builder()
                        .keyIdentifier(activeKeyIdentifier)
                        .algorithm(ALGORITHM)
                        .keyLengthBits(256)
                        .status("ACTIVE")
                        .keyChecksum(checksum)
                        .purpose(DEFAULT_PURPOSE)
                        .activatedAt(OffsetDateTime.now())
                        .createdBy("SYSTEM_INITIALIZATION")
                        .build();
                keyRepository.save(entity);
                log.info("Saved initial encryption key metadata for kid={}", activeKeyIdentifier);
            }
        } catch (Exception e) {
            log.warn("Database key initialization skipped or already complete: {}", e.getMessage());
        }
    }

    private byte[] resolveKeyBytes(String keyHexOrBase64) {
        if (keyHexOrBase64 != null && !keyHexOrBase64.isBlank()) {
            try {
                if (keyHexOrBase64.length() == 64) { // 32-byte hex string
                    byte[] bytes = new byte[32];
                    for (int i = 0; i < 32; i++) {
                        bytes[i] = (byte) Integer.parseInt(keyHexOrBase64.substring(i * 2, i * 2 + 2), 16);
                    }
                    return bytes;
                }
                byte[] decoded = Base64.getDecoder().decode(keyHexOrBase64);
                if (decoded.length >= 32) return Arrays.copyOf(decoded, 32);
            } catch (Exception ignored) {}
            byte[] raw = keyHexOrBase64.getBytes(StandardCharsets.UTF_8);
            if (raw.length >= 32) return Arrays.copyOf(raw, 32);
        }
        // Safe 256-bit (32 bytes) seed for local dev/testing
        byte[] defaultBytes = "hyrrapp-aes-256-gcm-master-encryption-key-for-support!".getBytes(StandardCharsets.UTF_8);
        return Arrays.copyOf(defaultBytes, 32);
    }

    @Override
    public EncryptionResultDto encrypt(EncryptionRequest request) {
        return encrypt(request.getPlaintext(), request.getAadContext(), request.getKeyIdentifier());
    }

    @Override
    public EncryptionResultDto encrypt(String plaintext, String aadContext) {
        return encrypt(plaintext, aadContext, null);
    }

    private EncryptionResultDto encrypt(String plaintext, String aadContext, String requestedKid) {
        if (plaintext == null) {
            throw new IllegalArgumentException("Plaintext cannot be null");
        }

        String kid = (requestedKid != null && !requestedKid.isBlank()) ? requestedKid : this.activeKeyIdentifier;
        SecretKey secretKey = inMemoryKeyMap.get(kid);
        if (secretKey == null) {
            throw new SecurityException("Requested encryption key identifier not available in key registry: " + kid);
        }

        try {
            // Generate fresh, cryptographically random 12-byte IV (nonce)
            byte[] iv = new byte[GCM_NONCE_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);

            // Bind Additional Authenticated Data (AAD) if specified
            boolean aadBound = false;
            if (aadContext != null && !aadContext.isBlank()) {
                cipher.updateAAD(aadContext.getBytes(StandardCharsets.UTF_8));
                aadBound = true;
            }

            byte[] ciphertextWithTag = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            String ivBase64 = Base64.getEncoder().encodeToString(iv);
            String ciphertextBase64 = Base64.getEncoder().encodeToString(ciphertextWithTag);

            EncryptedPayloadEnvelope envelope = EncryptedPayloadEnvelope.builder()
                    .version("v1")
                    .keyId(kid)
                    .iv(ivBase64)
                    .ciphertext(ciphertextBase64)
                    .aadBinding(aadContext)
                    .build();

            return EncryptionResultDto.builder()
                    .keyIdentifier(kid)
                    .serializedEnvelope(envelope.toCanonicalString())
                    .algorithm(ALGORITHM)
                    .aadBound(aadBound)
                    .structuredEnvelope(envelope)
                    .build();

        } catch (Exception e) {
            log.error("Encryption operation failed: {}", e.getMessage());
            throw new SecurityException("Failed to perform AES-256-GCM encryption", e);
        }
    }

    @Override
    public DecryptionResultDto decrypt(DecryptionRequest request) {
        String plaintext = decrypt(request.getSerializedEnvelope(), request.getExpectedAadContext());
        EncryptedPayloadEnvelope envelope = EncryptedPayloadEnvelope.parse(request.getSerializedEnvelope());
        return DecryptionResultDto.builder()
                .plaintext(plaintext)
                .keyIdentifier(envelope.getKeyId())
                .verified(true)
                .algorithm(ALGORITHM)
                .build();
    }

    @Override
    public String decrypt(String serializedEnvelope, String expectedAadContext) {
        if (serializedEnvelope == null || serializedEnvelope.isBlank()) {
            throw new IllegalArgumentException("Serialized envelope cannot be null or blank");
        }

        EncryptedPayloadEnvelope envelope = EncryptedPayloadEnvelope.parse(serializedEnvelope);
        SecretKey secretKey = inMemoryKeyMap.get(envelope.getKeyId());
        if (secretKey == null) {
            throw new SecurityException("Unknown, retired, or unconfigured encryption key identifier: " + envelope.getKeyId());
        }

        try {
            byte[] iv = Base64.getDecoder().decode(envelope.getIv());
            byte[] ciphertextWithTag = Base64.getDecoder().decode(envelope.getCiphertext());

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

            // Verify AAD context binding
            if (expectedAadContext != null && !expectedAadContext.isBlank()) {
                cipher.updateAAD(expectedAadContext.getBytes(StandardCharsets.UTF_8));
            }

            byte[] plaintextBytes = cipher.doFinal(ciphertextWithTag);
            return new String(plaintextBytes, StandardCharsets.UTF_8);

        } catch (Exception e) {
            log.warn("Decryption failed for keyId={} (possible tampering, tag mismatch, or AAD mismatch): {}",
                    envelope.getKeyId(), e.getClass().getSimpleName());
            throw new SecurityException("Cryptographic decryption failed: authentication tag verification failure or context mismatch", e);
        }
    }

    @Override
    public List<EncryptionKeyMetadataDto> listEncryptionKeys() {
        return keyRepository.findAll().stream()
                .map(this::toMetadataDto)
                .collect(Collectors.toList());
    }

    @Override
    public EncryptionKeyMetadataDto getActiveKeyMetadata() {
        return keyRepository.findByKeyIdentifier(this.activeKeyIdentifier)
                .map(this::toMetadataDto)
                .orElseGet(() -> EncryptionKeyMetadataDto.builder()
                        .keyIdentifier(this.activeKeyIdentifier)
                        .algorithm(ALGORITHM)
                        .keyLengthBits(256)
                        .status("ACTIVE")
                        .purpose(DEFAULT_PURPOSE)
                        .build());
    }

    @Override
    @Transactional
    public synchronized KeyRotationStatusDto rotateEncryptionKey(String initiatedBy, int gracePeriodDays) {
        String previousKid = this.activeKeyIdentifier;
        String newKid = "key-aes-gcm-" + OffsetDateTime.now().getYear() + "-v" + (inMemoryKeyMap.size() + 1);

        byte[] newKeyBytes = new byte[32];
        secureRandom.nextBytes(newKeyBytes);
        SecretKey newKey = new SecretKeySpec(newKeyBytes, "AES");
        inMemoryKeyMap.put(newKid, newKey);

        String checksum = computeSha256Hex(newKeyBytes);

        // Update previous key entity to RETAINED
        keyRepository.findByKeyIdentifier(previousKid).ifPresent(prev -> {
            prev.setStatus("RETAINED");
            prev.setRetainedUntil(OffsetDateTime.now().plusDays(gracePeriodDays > 0 ? gracePeriodDays : 7));
            keyRepository.save(prev);
        });

        // Save new active key entity
        SupportEncryptionKeyEntity newKeyEntity = SupportEncryptionKeyEntity.builder()
                .keyIdentifier(newKid)
                .algorithm(ALGORITHM)
                .keyLengthBits(256)
                .status("ACTIVE")
                .keyChecksum(checksum)
                .purpose(DEFAULT_PURPOSE)
                .activatedAt(OffsetDateTime.now())
                .createdBy(initiatedBy != null ? initiatedBy : "SECURITY_ADMIN")
                .build();
        keyRepository.save(newKeyEntity);

        this.activeKeyIdentifier = newKid;
        log.info("Rotated application encryption key from {} to {}", previousKid, newKid);

        String rotationId = "ROT-ENC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SupportKeyRotationHistoryEntity history = SupportKeyRotationHistoryEntity.builder()
                .rotationId(rotationId)
                .keyCategory("APP_ENCRYPTION_KEY")
                .previousKeyIdentifier(previousKid)
                .newKeyIdentifier(newKid)
                .status("COMPLETED")
                .recordsMigrated(0)
                .recordsFailed(0)
                .initiatedBy(initiatedBy != null ? initiatedBy : "SECURITY_ADMIN")
                .initiatedAt(OffsetDateTime.now())
                .completedAt(OffsetDateTime.now())
                .build();
        rotationRepository.save(history);

        return toRotationStatusDto(history);
    }

    private EncryptionKeyMetadataDto toMetadataDto(SupportEncryptionKeyEntity e) {
        return EncryptionKeyMetadataDto.builder()
                .id(e.getId())
                .keyIdentifier(e.getKeyIdentifier())
                .algorithm(e.getAlgorithm())
                .keyLengthBits(e.getKeyLengthBits())
                .status(e.getStatus())
                .keyChecksum(e.getKeyChecksum())
                .purpose(e.getPurpose())
                .activatedAt(e.getActivatedAt())
                .retainedUntil(e.getRetainedUntil())
                .retiredAt(e.getRetiredAt())
                .createdBy(e.getCreatedBy())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private KeyRotationStatusDto toRotationStatusDto(SupportKeyRotationHistoryEntity h) {
        return KeyRotationStatusDto.builder()
                .rotationId(h.getRotationId())
                .keyCategory(h.getKeyCategory())
                .previousKeyIdentifier(h.getPreviousKeyIdentifier())
                .newKeyIdentifier(h.getNewKeyIdentifier())
                .status(h.getStatus())
                .recordsMigrated(h.getRecordsMigrated())
                .recordsFailed(h.getRecordsFailed())
                .initiatedBy(h.getInitiatedBy())
                .initiatedAt(h.getInitiatedAt())
                .completedAt(h.getCompletedAt())
                .errorMessage(h.getErrorMessage())
                .build();
    }

    private String computeSha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return "unknown-checksum";
        }
    }
}

