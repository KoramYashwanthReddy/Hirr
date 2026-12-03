package com.hyrrapp.common.iam.pam;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.*;

@Entity
@Table(name = "iam_privileged_sessions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedSessionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "eligibility_id", nullable = false)
    private Long eligibilityId;

    @Column(name = "principal_id", nullable = false)
    private Long principalId;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Column(name = "issuer_id")
    private Long issuerId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 20)
    private PamScopeType scopeType;

    @Column(name = "resource_type", length = 64)
    private String resourceType;

    @Column(name = "resource_id", length = 120)
    private String resourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private PamTargetType targetType;

    @Column(name = "canonical_identifier", nullable = false, length = 180)
    private String canonicalIdentifier;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_mode", nullable = false, length = 20)
    private AccessMode accessMode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PamSessionStatus status;

    @Column(name = "requested_duration_minutes", nullable = false)
    private int requestedDurationMinutes;

    @Column(name = "effective_from")
    private Instant effectiveFrom;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(nullable = false, length = 500)
    private String justification;

    @Column(name = "incident_reference", length = 120)
    private String incidentReference;

    @Column(name = "intent_digest", nullable = false, length = 128)
    private String intentDigest;

    @Column(name = "required_approvals", nullable = false)
    @Builder.Default
    private int requiredApprovals = 2;

    @Column(name = "security_governance_approved", nullable = false)
    @Builder.Default
    private boolean securityGovernanceApproved = false;

    @Column(name = "step_up_token", length = 64)
    private String stepUpToken;

    @Column(name = "step_up_verified_at")
    private Instant stepUpVerifiedAt;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by")
    private Long revokedBy;

    @Column(name = "revocation_reason", length = 500)
    private String revocationReason;

    @Column(name = "expired_at")
    private Instant expiredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 24)
    @Builder.Default
    private ReviewStatus reviewStatus = ReviewStatus.NOT_REQUIRED;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_findings", length = 1000)
    private String reviewFindings;

    @Column(name = "linked_temporal_access_id")
    private Long linkedTemporalAccessId;

    @Column(name = "security_revision", nullable = false)
    @Builder.Default
    private long securityRevision = 0L;

    @Column(name = "idempotency_key", length = 120)
    private String idempotencyKey;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
