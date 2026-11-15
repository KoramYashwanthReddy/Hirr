package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

/**
 * Structured cryptographic envelope for AES-256-GCM ciphertext.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EncryptedPayloadEnvelope {

    @Builder.Default
    private String version = "v1";

    private String keyId;

    private String iv; // Base64 encoded 12-byte nonce

    private String ciphertext; // Base64 encoded ciphertext + 128-bit authentication tag

    private String aadBinding; // Context identifier bound during encryption

    /**
     * Serializes envelope to canonical string format: v1:{keyId}:{iv}:{ciphertext}
     */
    public String toCanonicalString() {
        return String.format("%s:%s:%s:%s", version, keyId, iv, ciphertext);
    }

    /**
     * Parses canonical envelope string: v1:{keyId}:{iv}:{ciphertext}
     */
    public static EncryptedPayloadEnvelope parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Raw encrypted envelope cannot be null or empty");
        }
        String[] parts = raw.split(":", 4);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Malformed encrypted envelope format. Expected v1:{keyId}:{iv}:{ciphertext}");
        }
        return EncryptedPayloadEnvelope.builder()
                .version(parts[0])
                .keyId(parts[1])
                .iv(parts[2])
                .ciphertext(parts[3])
                .build();
    }
}

