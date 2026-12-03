package com.hyrrapp.common.iam.temporal;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.temporal.TemporalAccessModels.*;

@Entity
@Table(name = "iam_temporal_access_requests", indexes = {
        @Index(name = "idx_iam_temporal_access_lifecycle", columnList = "status,effective_from,expires_at"),
        @Index(name = "idx_iam_temporal_access_tenant_status", columnList = "tenant_id,status,expires_at"),
        @Index(name = "idx_iam_temporal_access_principal_status", columnList = "principal_id,status,expires_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemporalAccessRequestEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "principal_id", nullable = false)
    private Long principalId;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 20)
    private TemporalScopeType scopeType;

    @Column(name = "resource_type", length = 64)
    private String resourceType;

    @Column(name = "resource_id", length = 120)
    private String resourceId;

    @Column(name = "organization_unit", length = 120)
    private String organizationUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 20)
    private TargetType targetType;

    @Column(name = "canonical_identifier", nullable = false, length = 180)
    private String canonicalIdentifier;

    @Enumerated(EnumType.STRING)
    @Column(name = "grant_effect", nullable = false, length = 10)
    @Builder.Default
    private GrantEffect grantEffect = GrantEffect.ALLOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "access_tier", nullable = false, length = 20)
    private AccessTier accessTier;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_kind", nullable = false, length = 20)
    @Builder.Default
    private RequestKind requestKind = RequestKind.NEW;

    @Column(name = "parent_temporal_id")
    private Long parentTemporalId;

    @Column(name = "linked_access_request_id")
    private Long linkedAccessRequestId;

    @Column(name = "linked_role_assignment_id")
    private Long linkedRoleAssignmentId;

    @Column(name = "linked_permission_grant_id")
    private Long linkedPermissionGrantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TemporalStatus status;

    @Column(name = "effective_from", nullable = false)
    private Instant effectiveFrom;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, length = 500)
    private String justification;

    @Column(name = "approval_reference", length = 160)
    private String approvalReference;

    @Column(name = "approver_id")
    private Long approverId;

    @Column(name = "approved_at")
    private Instant approvedAt;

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

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "reminder_sent_at")
    private Instant reminderSentAt;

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
