package com.hyrrapp.modules.integration.consent.entity;

import com.hyrrapp.modules.integration.consent.model.AuthorizationMethod;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.model.ProviderAuthStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Authoritative record of integration consent and granted scope authorization.
 */
@Entity
@Table(
        name = "integration_consents",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_integ_consent_key", columnNames = {"consent_key"})
        },
        indexes = {
                @Index(name = "idx_integ_consent_key", columnList = "consent_key"),
                @Index(name = "idx_integ_consent_instance_id", columnList = "instance_id"),
                @Index(name = "idx_integ_consent_status", columnList = "status"),
                @Index(name = "idx_integ_consent_scope_company", columnList = "scope, company_id"),
                @Index(name = "idx_integ_consent_scope_user", columnList = "scope, user_id"),
                @Index(name = "idx_integ_consent_expires_at", columnList = "expires_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationConsent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consent_key", nullable = false, unique = true, length = 64)
    private String consentKey;

    @Column(name = "instance_id", nullable = false)
    private Long instanceId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    private IntegrationScope scope;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "requesting_user_id", nullable = false)
    private Long requestingUserId;

    @Column(name = "requested_scopes", nullable = false, length = 1000)
    private String requestedScopes;

    @Column(name = "granted_scopes", length = 1000)
    private String grantedScopes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ConsentStatus status = ConsentStatus.PENDING;

    @Column(name = "access_purpose", length = 500)
    private String accessPurpose;

    @Column(name = "disclosure_version", nullable = false, length = 50)
    @Builder.Default
    private String disclosureVersion = "v1.0";

    @Enumerated(EnumType.STRING)
    @Column(name = "authorization_method", nullable = false, length = 50)
    @Builder.Default
    private AuthorizationMethod authorizationMethod = AuthorizationMethod.OAUTH2_PKCE;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_auth_status", nullable = false, length = 50)
    @Builder.Default
    private ProviderAuthStatus providerAuthStatus = ProviderAuthStatus.PENDING_VERIFICATION;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    @Column(name = "rejected_by_user_id")
    private Long rejectedByUserId;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by_user_id")
    private Long revokedByUserId;

    @Column(name = "revocation_reason", length = 500)
    private String revocationReason;

    @Column(name = "remote_revocation_status", nullable = false, length = 30)
    @Builder.Default
    private String remoteRevocationStatus = "NOT_ATTEMPTED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void onCreate() {
        if (this.consentKey == null || this.consentKey.isBlank()) {
            this.consentKey = "csnt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        if (this.status == null) {
            this.status = ConsentStatus.PENDING;
        }
        if (this.providerAuthStatus == null) {
            this.providerAuthStatus = ProviderAuthStatus.PENDING_VERIFICATION;
        }
        if (this.authorizationMethod == null) {
            this.authorizationMethod = AuthorizationMethod.OAUTH2_PKCE;
        }
        if (this.disclosureVersion == null) {
            this.disclosureVersion = "v1.0";
        }
        if (this.remoteRevocationStatus == null) {
            this.remoteRevocationStatus = "NOT_ATTEMPTED";
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return this.status == ConsentStatus.EXPIRED ||
                (this.expiresAt != null && LocalDateTime.now().isAfter(this.expiresAt));
    }

    public boolean isCurrentlyAuthorized() {
        return this.status == ConsentStatus.APPROVED && !isExpired();
    }

    public Set<String> getRequestedScopesSet() {
        if (requestedScopes == null || requestedScopes.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(requestedScopes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }

    public Set<String> getGrantedScopesSet() {
        if (grantedScopes == null || grantedScopes.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(grantedScopes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());
    }
}
