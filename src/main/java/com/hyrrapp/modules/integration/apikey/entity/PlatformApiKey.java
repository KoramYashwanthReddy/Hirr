package com.hyrrapp.modules.integration.apikey.entity;

import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
@Table(
        name = "platform_api_keys",
        indexes = {
                @Index(name = "idx_pak_identifier", columnList = "key_identifier", unique = true),
                @Index(name = "idx_pak_scope_company", columnList = "ownership_scope, company_id"),
                @Index(name = "idx_pak_owner_user", columnList = "owner_user_id"),
                @Index(name = "idx_pak_status", columnList = "status"),
                @Index(name = "idx_pak_expires_at", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlatformApiKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "key_identifier", nullable = false, unique = true, length = 64)
    private String keyIdentifier;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_scope", nullable = false, length = 30)
    private IntegrationScope ownershipScope;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "key_prefix", nullable = false, length = 32)
    private String keyPrefix;

    @Column(name = "key_hash", nullable = false, length = 128)
    private String keyHash;

    @Column(name = "scopes", nullable = false, length = 500)
    private String scopes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ApiKeyStatus status = ApiKeyStatus.ACTIVE;

    @Column(name = "environment", nullable = false, length = 30)
    @Builder.Default
    private String environment = "live";

    @Column(name = "rate_limit_per_minute")
    private Integer rateLimitPerMinute;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by_user_id")
    private Long revokedByUserId;

    @Column(name = "revocation_reason", length = 500)
    private String revocationReason;

    @Column(name = "rotated_from_key_id")
    private Long rotatedFromKeyId;

    @Column(name = "created_by", nullable = false, length = 100)
    private String createdBy;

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
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.status == null) {
            this.status = ApiKeyStatus.ACTIVE;
        }
        if (this.environment == null) {
            this.environment = "live";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Set<ApiKeyScopePermission> getScopePermissions() {
        if (this.scopes == null || this.scopes.isBlank()) {
            return new HashSet<>();
        }
        return Arrays.stream(this.scopes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(ApiKeyScopePermission::fromString)
                .collect(Collectors.toSet());
    }

    public void setScopePermissions(Set<ApiKeyScopePermission> permissions) {
        if (permissions == null || permissions.isEmpty()) {
            this.scopes = "";
        } else {
            this.scopes = permissions.stream()
                    .map(ApiKeyScopePermission::name)
                    .sorted()
                    .collect(Collectors.joining(","));
        }
    }

    public boolean isExpired() {
        return this.expiresAt != null && LocalDateTime.now().isAfter(this.expiresAt);
    }

    public boolean isUsable() {
        return this.status == ApiKeyStatus.ACTIVE && !isExpired();
    }
}
