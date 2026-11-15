package com.hyrrapp.modules.support.security.protection.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

/**
 * Metadata record for application-level encryption keys.
 * Raw key bytes are strictly excluded from the database and loaded from secure environment/provider.
 */
@Entity
@Table(name = "support_security_encryption_keys", indexes = {
    @Index(name = "idx_sec_enc_keys_kid", columnList = "key_identifier"),
    @Index(name = "idx_sec_enc_keys_status", columnList = "status"),
    @Index(name = "idx_sec_enc_keys_purpose", columnList = "purpose")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportEncryptionKeyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "key_identifier", nullable = false, unique = true, length = 64)
    private String keyIdentifier;

    @Column(name = "algorithm", nullable = false, length = 32)
    @Builder.Default
    private String algorithm = "AES/GCM/NoPadding";

    @Column(name = "key_length_bits", nullable = false)
    @Builder.Default
    private Integer keyLengthBits = 256;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, RETAINED, RETIRED

    @Column(name = "key_checksum", nullable = false, length = 64)
    private String keyChecksum; // SHA-256 digest of key material for integrity check only

    @Column(name = "purpose", nullable = false, length = 64)
    private String purpose; // APPLICATION_DATA_ENCRYPTION, WEBHOOK_SECRET_ENCRYPTION

    @Column(name = "activated_at", nullable = false)
    @Builder.Default
    private OffsetDateTime activatedAt = OffsetDateTime.now();

    @Column(name = "retained_until")
    private OffsetDateTime retainedUntil;

    @Column(name = "retired_at")
    private OffsetDateTime retiredAt;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}

