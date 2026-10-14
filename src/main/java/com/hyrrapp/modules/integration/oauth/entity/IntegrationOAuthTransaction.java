package com.hyrrapp.modules.integration.oauth.entity;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.oauth.model.OAuthTransactionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Ephemeral authorization transaction binding state, PKCE verifier, and initiating context.
 * Enforces single-use consumption and automatic expiration.
 */
@Entity
@Table(
        name = "integration_oauth_transactions",
        indexes = {
                @Index(name = "idx_oauth_tx_state", columnList = "state", unique = true),
                @Index(name = "idx_oauth_tx_status", columnList = "status"),
                @Index(name = "idx_oauth_tx_expires", columnList = "expires_at"),
                @Index(name = "idx_oauth_tx_inst", columnList = "instance_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationOAuthTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, unique = true, length = 64)
    private String transactionId;

    @Column(name = "state", nullable = false, unique = true, length = 128)
    private String state;

    @Column(name = "instance_id")
    private Long instanceId;

    @Column(name = "wizard_session_id", length = 64)
    private String wizardSessionId;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 30)
    private IntegrationScope scope;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "code_verifier", length = 128)
    private String codeVerifier;

    @Column(name = "nonce", length = 128)
    private String nonce;

    @Column(name = "redirect_uri", nullable = false, length = 500)
    private String redirectUri;

    @Column(name = "requested_scopes", length = 500)
    private String requestedScopes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private OAuthTransactionStatus status = OAuthTransactionStatus.INITIATED;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.expiresAt == null) this.expiresAt = now.plusMinutes(15);
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }
}
