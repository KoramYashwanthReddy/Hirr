package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.TokenScope;
import com.hyrrapp.modules.referral.model.TokenStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_tokens",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_ref_token_value", columnNames = {"token_value"})
        },
        indexes = {
                @Index(name = "idx_ref_tokens_token_value", columnList = "token_value"),
                @Index(name = "idx_ref_tokens_campaign", columnList = "company_id, campaign_id, status"),
                @Index(name = "idx_ref_tokens_job", columnList = "campaign_id, job_id"),
                @Index(name = "idx_ref_tokens_idempotency", columnList = "company_id, idempotency_key"),
                @Index(name = "idx_ref_tokens_expiration", columnList = "status, expires_at"),
                @Index(name = "idx_ref_tokens_revocation", columnList = "company_id, status, revoked_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class ReferralTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_value", nullable = false, length = 128)
    private String tokenValue;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "token_scope", nullable = false, length = 32)
    @Builder.Default
    private TokenScope tokenScope = TokenScope.CAMPAIGN;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private TokenStatus status = TokenStatus.ACTIVE;

    @Column(name = "token_format_version", nullable = false, length = 16)
    @Builder.Default
    private String tokenFormatVersion = "v1";

    @Column(name = "entropy_bits", nullable = false)
    @Builder.Default
    private Integer entropyBits = 192;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Module 14: Lifecycle, Expiration & Revocation fields
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by_user_id")
    private Long revokedByUserId;

    @Column(name = "revocation_reason", length = 255)
    private String revocationReason;

    @Column(name = "revocation_reason_code", length = 64)
    private String revocationReasonCode;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isExpired() {
        return this.status == TokenStatus.EXPIRED ||
                (this.expiresAt != null && LocalDateTime.now().isAfter(this.expiresAt));
    }

    public boolean isRevoked() {
        return this.status == TokenStatus.REVOKED;
    }

    public boolean isCurrentlyValid() {
        return this.status == TokenStatus.ACTIVE && !isExpired();
    }
}
