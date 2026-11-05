package com.hyrrapp.modules.billing.security.abuse;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_temporary_restrictions", indexes = {
        @Index(name = "idx_sec_restrictions_target", columnList = "target_identifier, scope, active, expires_at"),
        @Index(name = "idx_sec_restrictions_active", columnList = "active, expires_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingTemporaryRestrictionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "restriction_id", nullable = false, unique = true, length = 128)
    private String restrictionId;

    @Column(name = "restriction_type", nullable = false, length = 32)
    private String restrictionType; // IP, USER, TENANT

    @Column(name = "target_identifier", nullable = false, length = 150)
    private String targetIdentifier;

    @Column(nullable = false, length = 64)
    @Builder.Default
    private String scope = "ALL_BILLING"; // CHECKOUT, PAYMENT_VERIFY, EXPORTS, ALL_BILLING

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String severity = "HIGH";

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "released_by", length = 150)
    private String releasedBy;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "release_reason", length = 500)
    private String releaseReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) this.createdAt = LocalDateTime.now();
    }

    public boolean isExpired(LocalDateTime now) {
        return expiresAt != null && expiresAt.isBefore(now);
    }
}

