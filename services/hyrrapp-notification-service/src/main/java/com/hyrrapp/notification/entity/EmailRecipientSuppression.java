package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 22: Privacy-Safe Email Recipient Suppression Entity.
 *
 * Stores a keyed HMAC-SHA256 digest of the normalized recipient email (recipientHash)
 * together with a masked representation (maskedRecipient) rather than raw plaintext email
 * addresses in the suppression list table.
 */
@Entity
@Table(
        name = "email_recipient_suppressions",
        indexes = {
                @Index(name = "idx_email_supp_hash_status", columnList = "recipient_hash, status"),
                @Index(name = "idx_email_supp_tenant_status", columnList = "tenant_id, status"),
                @Index(name = "idx_email_supp_reason", columnList = "reason, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailRecipientSuppression {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_hash", nullable = false, length = 64)
    private String recipientHash;

    @Column(name = "masked_recipient", nullable = false, length = 120)
    private String maskedRecipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 30)
    @Builder.Default
    private SuppressionScope scopeType = SuppressionScope.GLOBAL;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "communication_purpose", length = 60)
    private String communicationPurpose;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 60)
    private SuppressionReason reason;

    @Column(name = "bounce_category", length = 60)
    private String bounceCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private SuppressionStatus status = SuppressionStatus.ACTIVE;

    @Column(name = "provider_id", length = 60)
    private String providerId;

    @Column(name = "source_event_id", length = 120)
    private String sourceEventId;

    @Column(name = "soft_bounce_count", nullable = false)
    @Builder.Default
    private int softBounceCount = 0;

    @Column(name = "created_by", length = 120)
    private String createdBy;

    @Column(name = "unsuppressed_by", length = 120)
    private String unsuppressedBy;

    @Column(name = "unsuppressed_reason", length = 500)
    private String unsuppressedReason;

    @Column(name = "unsuppressed_at")
    private LocalDateTime unsuppressedAt;

    @Column(name = "correlation_id", length = 120)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "lock_version", nullable = false)
    @Builder.Default
    private Long lockVersion = 0L;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.scopeType == null) {
            this.scopeType = SuppressionScope.GLOBAL;
        }
        if (this.status == null) {
            this.status = SuppressionStatus.ACTIVE;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public enum SuppressionScope {
        GLOBAL,
        TENANT,
        PURPOSE
    }

    public enum SuppressionReason {
        HARD_BOUNCE,
        SPAM_COMPLAINT,
        SOFT_BOUNCE_THRESHOLD_EXCEEDED,
        MANUAL_ADMIN,
        CONSENT_WITHDRAWN
    }

    public enum SuppressionStatus {
        ACTIVE,
        UNSUPPRESSED
    }
}

