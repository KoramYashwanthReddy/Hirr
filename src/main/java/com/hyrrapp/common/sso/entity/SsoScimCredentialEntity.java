package com.hyrrapp.common.sso.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_sso_scim_credentials",
        indexes = {
                @Index(name = "idx_sso_scim_token_hash", columnList = "token_hash_sha256"),
                @Index(name = "idx_sso_scim_config_id", columnList = "config_id")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoScimCredentialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "credential_id", nullable = false, unique = true, length = 64)
    private String credentialId;

    @Column(name = "config_id", nullable = false, length = 64)
    private String configId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "token_hash_sha256", nullable = false, unique = true, length = 64)
    private String tokenHashSha256;

    @Column(name = "token_preview", nullable = false, length = 16)
    private String tokenPreview;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, REVOKED, ROTATED

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

