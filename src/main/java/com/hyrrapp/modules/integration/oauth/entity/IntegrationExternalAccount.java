package com.hyrrapp.modules.integration.oauth.entity;

import com.hyrrapp.modules.integration.oauth.model.ExternalAccountStatus;
import com.hyrrapp.modules.integration.oauth.model.RemoteRevocationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Long-lived association linking an integration instance with a verified external account identity.
 */
@Entity
@Table(
        name = "integration_external_accounts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ext_acc_instance", columnNames = {"instance_id"})
        },
        indexes = {
                @Index(name = "idx_ext_acc_instance_id", columnList = "instance_id"),
                @Index(name = "idx_ext_acc_provider_ext_id", columnList = "provider_id, external_account_id"),
                @Index(name = "idx_ext_acc_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationExternalAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id", nullable = false, unique = true)
    private Long instanceId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "external_account_id", nullable = false, length = 150)
    private String externalAccountId;

    @Column(name = "display_name", length = 150)
    private String displayName;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "granted_scopes", length = 500)
    private String grantedScopes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ExternalAccountStatus status = ExternalAccountStatus.CONNECTED;

    @Column(name = "connected_at", nullable = false)
    private LocalDateTime connectedAt;

    @Column(name = "last_authorized_at", nullable = false)
    private LocalDateTime lastAuthorizedAt;

    @Column(name = "token_expires_at")
    private LocalDateTime tokenExpiresAt;

    @Column(name = "last_refresh_at")
    private LocalDateTime lastRefreshAt;

    @Column(name = "disconnected_at")
    private LocalDateTime disconnectedAt;

    @Column(name = "disconnection_reason", length = 500)
    private String disconnectionReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "remote_revocation_status", nullable = false, length = 30)
    @Builder.Default
    private RemoteRevocationStatus remoteRevocationStatus = RemoteRevocationStatus.NOT_SUPPORTED;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.connectedAt == null) this.connectedAt = now;
        if (this.lastAuthorizedAt == null) this.lastAuthorizedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
