package com.hyrrapp.modules.support.security.protection.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

/**
 * Entity representing an authenticated machine-to-machine service identity.
 * Stores only cryptographic SHA-256 hashes of issued API keys; plaintext keys are NEVER persisted.
 */
@Entity
@Table(name = "support_security_service_identities", indexes = {
    @Index(name = "idx_sec_svc_ident_code", columnList = "service_code"),
    @Index(name = "idx_sec_svc_ident_hash", columnList = "api_key_hash"),
    @Index(name = "idx_sec_svc_ident_status", columnList = "status"),
    @Index(name = "idx_sec_svc_ident_company", columnList = "company_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportServiceIdentityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "service_code", nullable = false, unique = true, length = 64)
    private String serviceCode;

    @Column(name = "service_name", nullable = false, length = 128)
    private String serviceName;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "api_key_prefix", nullable = false, length = 16)
    private String apiKeyPrefix;

    @Column(name = "api_key_hash", nullable = false, length = 128)
    private String apiKeyHash;

    @Column(name = "allowed_scopes", nullable = false, length = 512)
    private String allowedScopes;

    @Column(name = "rate_limit_rpm", nullable = false)
    @Builder.Default
    private Integer rateLimitRpm = 120;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, SUSPENDED, REVOKED

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "last_authenticated_at")
    private OffsetDateTime lastAuthenticatedAt;

    @Column(name = "expires_at")
    private OffsetDateTime expiresAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    @Column(name = "revocation_reason", length = 256)
    private String revocationReason;
}

