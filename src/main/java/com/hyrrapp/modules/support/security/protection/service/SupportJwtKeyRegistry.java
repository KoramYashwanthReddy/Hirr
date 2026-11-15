package com.hyrrapp.modules.support.security.protection.service;

import com.hyrrapp.config.JwtProperties;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enterprise JWT Key Registry supporting zero-downtime key rotation with key identifiers (kid),
 * active vs retained verification keys, algorithm verification, and retirement policies.
 */
@Slf4j
@Component
public class SupportJwtKeyRegistry {

    @Value("${hyrrapp.jwt.secret:}")
    private String configuredSecret;

    @Autowired(required = false)
    private JwtProperties jwtProperties;

    @Getter
    private volatile String activeKeyId = "jwt-hmac-2026-v1";

    private final Map<String, KeyHolder> keyRegistry = new ConcurrentHashMap<>();

    private static final Set<String> ALLOWED_ALGORITHMS = Set.of("HS256", "HS384", "HS512");

    @Getter
    @lombok.AllArgsConstructor
    public static class KeyHolder {
        private final String keyId;
        private final SecretKey key;
        private final String algorithm;
        private final String checksum;
        private final OffsetDateTime activatedAt;
        private OffsetDateTime retainedUntil;
        private volatile boolean active;
    }

    @PostConstruct
    public void init() {
        byte[] keyBytes = resolveInitialKeyBytes();
        SecretKey initialKey = Keys.hmacShaKeyFor(keyBytes);
        String checksum = computeSha256Hex(keyBytes);

        KeyHolder primaryHolder = new KeyHolder(
                activeKeyId,
                initialKey,
                "HS256",
                checksum,
                OffsetDateTime.now(),
                null,
                true
        );
        keyRegistry.put(activeKeyId, primaryHolder);
        log.info("Initialized SupportJwtKeyRegistry with active kid={}", activeKeyId);
    }

    private byte[] resolveInitialKeyBytes() {
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            try {
                byte[] decoded = Decoders.BASE64.decode(configuredSecret);
                if (decoded.length >= 32) return decoded;
            } catch (Exception ignored) {}
            byte[] rawBytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
            if (rawBytes.length >= 32) return rawBytes;
        }
        // Safe 256-bit fallback for local dev when unset
        return "hyrrapp-jwt-master-key-rotation-seed-minimum-256-bits-ok!".getBytes(StandardCharsets.UTF_8);
    }

    public SecretKey getActiveSigningKey() {
        KeyHolder holder = keyRegistry.get(activeKeyId);
        if (holder != null) {
            return holder.getKey();
        }
        throw new IllegalStateException("No active JWT signing key registered for kid=" + activeKeyId);
    }

    public Optional<SecretKey> getVerificationKey(String kid) {
        if (kid == null || kid.isBlank()) {
            // Legacy token without kid header: fallback to active key
            KeyHolder active = keyRegistry.get(activeKeyId);
            return active != null ? Optional.of(active.getKey()) : Optional.empty();
        }

        KeyHolder holder = keyRegistry.get(kid);
        if (holder != null) {
            // Check if key is active or still within retained window
            if (holder.isActive() || holder.getRetainedUntil() == null || holder.getRetainedUntil().isAfter(OffsetDateTime.now())) {
                return Optional.of(holder.getKey());
            } else {
                log.warn("JWT verification attempted with expired retained kid={}", kid);
                return Optional.empty();
            }
        }
        log.warn("JWT verification key not found for unknown kid={}", kid);
        return Optional.empty();
    }

    public boolean isAlgorithmAllowed(String alg) {
        if (alg == null) return false;
        return ALLOWED_ALGORITHMS.contains(alg.toUpperCase(Locale.ROOT));
    }

    public synchronized void rotateActiveKey(String newKid, byte[] newKeyBytes, int retentionDays) {
        if (newKid == null || newKid.isBlank()) {
            throw new IllegalArgumentException("New kid cannot be blank");
        }
        if (newKeyBytes == null || newKeyBytes.length < 32) {
            throw new IllegalArgumentException("New key material must be at least 256 bits (32 bytes)");
        }

        KeyHolder previous = keyRegistry.get(activeKeyId);
        if (previous != null) {
            previous.active = false;
            previous.retainedUntil = OffsetDateTime.now().plusDays(retentionDays > 0 ? retentionDays : 7);
            log.info("Retired previous JWT kid={} to retained status until {}", previous.getKeyId(), previous.getRetainedUntil());
        }

        SecretKey newKey = Keys.hmacShaKeyFor(newKeyBytes);
        String checksum = computeSha256Hex(newKeyBytes);
        KeyHolder newHolder = new KeyHolder(
                newKid,
                newKey,
                "HS256",
                checksum,
                OffsetDateTime.now(),
                null,
                true
        );
        keyRegistry.put(newKid, newHolder);
        this.activeKeyId = newKid;
        log.info("Activated new JWT signing kid={}", newKid);
    }

    public List<Map<String, Object>> getKeyStatusSummary() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (KeyHolder holder : keyRegistry.values()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("keyId", holder.getKeyId());
            map.put("algorithm", holder.getAlgorithm());
            map.put("active", holder.isActive());
            map.put("checksumPrefix", holder.getChecksum().substring(0, 8) + "...");
            map.put("activatedAt", holder.getActivatedAt().toString());
            map.put("retainedUntil", holder.getRetainedUntil() != null ? holder.getRetainedUntil().toString() : "INDEFINITE");
            list.add(map);
        }
        return list;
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

