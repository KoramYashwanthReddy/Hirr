package com.hyrrapp.modules.integration.vault.entity;

import com.hyrrapp.modules.integration.vault.model.CredentialStatus;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_credentials",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_integ_cred_instance", columnNames = {"instance_id"})
        },
        indexes = {
                @Index(name = "idx_integ_cred_status", columnList = "status"),
                @Index(name = "idx_integ_cred_expires", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationCredential {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id", nullable = false, unique = true)
    private Long instanceId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "credential_type", nullable = false, length = 50)
    private CredentialType credentialType;

    /**
     * Base64 encoded AES-256-GCM ciphertext containing the encrypted JSON map of credentials.
     * Raw credentials MUST NEVER be stored here.
     */
    @Column(name = "encrypted_payload", nullable = false, columnDefinition = "TEXT")
    private String encryptedPayload;

    /**
     * Base64 encoded 96-bit (12-byte) initialization vector / nonce used for GCM.
     */
    @Column(name = "nonce", nullable = false, length = 64)
    private String nonce;

    /**
     * Version of master key used during encryption (e.g., "v1").
     */
    @Column(name = "key_version", nullable = false, length = 32)
    private String keyVersion;

    /**
     * Encryption algorithm identifier (e.g., "AES/GCM/NoPadding").
     */
    @Column(name = "algorithm", nullable = false, length = 50)
    @Builder.Default
    private String algorithm = "AES/GCM/NoPadding";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private CredentialStatus status = CredentialStatus.ACTIVE;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "last_rotated_at")
    private LocalDateTime lastRotatedAt;

    @Column(name = "last_validated_at")
    private LocalDateTime lastValidatedAt;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
