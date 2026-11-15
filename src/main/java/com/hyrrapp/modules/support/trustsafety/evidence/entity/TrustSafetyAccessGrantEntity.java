package com.hyrrapp.modules.support.trustsafety.evidence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_access_grants", indexes = {
        @Index(name = "idx_tsag_investigation_id", columnList = "investigation_id"),
        @Index(name = "idx_tsag_user_id", columnList = "granted_to_user_id"),
        @Index(name = "idx_tsag_expires_at", columnList = "expires_at"),
        @Index(name = "idx_tsag_is_revoked", columnList = "is_revoked")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyAccessGrantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "grant_reference", nullable = false, unique = true, length = 64)
    private String grantReference;

    @Column(name = "investigation_id", nullable = false)
    private Long investigationId;

    @Column(name = "investigation_reference", nullable = false, length = 64)
    private String investigationReference;

    @Column(name = "evidence_id")
    private Long evidenceId;

    @Column(name = "evidence_reference", length = 64)
    private String evidenceReference;

    @Column(name = "granted_to_user_id", nullable = false)
    private Long grantedToUserId;

    @Column(name = "granted_to_email", nullable = false, length = 255)
    private String grantedToEmail;

    @Column(name = "permitted_operations", nullable = false, length = 255)
    @Builder.Default
    private String permittedOperations = "VIEW_METADATA"; // VIEW_METADATA, RETRIEVE_CONTENT, VERIFY_INTEGRITY, ALL_PERMITTED

    @Column(name = "justification", nullable = false, columnDefinition = "TEXT")
    private String justification;

    @Column(name = "granted_by_id", nullable = false, length = 64)
    private String grantedById;

    @Column(name = "granted_by_name", nullable = false, length = 255)
    private String grantedByName;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "is_revoked", nullable = false)
    @Builder.Default
    private Boolean isRevoked = false;

    @Column(name = "revoked_by_id", length = 64)
    private String revokedById;

    @Column(name = "revoked_by_name", length = 255)
    private String revokedByName;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revocation_reason", columnDefinition = "TEXT")
    private String revocationReason;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public boolean isExpired() {
        return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
    }

    public boolean isActive() {
        return !Boolean.TRUE.equals(isRevoked) && !isExpired();
    }
}

