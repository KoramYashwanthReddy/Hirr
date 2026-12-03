package com.hyrrapp.common.contract.accessassignment;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.contract.accessassignment.AccessAssignmentModels.*;

@Entity
@Table(name = "iam_role_assignments", uniqueConstraints = @UniqueConstraint(
        name = "uk_iam_role_assignment_scope", columnNames = {"principal_id", "canonical_role", "scope_type", "tenant_id", "scope_id", "source"}),
        indexes = {
                @Index(name = "idx_iam_role_assignments_principal_status", columnList = "principal_id,status"),
                @Index(name = "idx_iam_role_assignments_tenant_status", columnList = "tenant_id,status")
        })
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class RoleAssignmentEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "canonical_role", nullable = false, length = 120) private String canonicalRole;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private ScopeType scopeType;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "scope_id", length = 120) private String scopeId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private AssignmentSource source;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private AssignmentStatus status;
    @Column(name = "assigned_by", nullable = false, length = 160) private String assignedBy;
    @Column(nullable = false, length = 500) private String justification;
    @Column(name = "effective_at", nullable = false) private Instant effectiveAt;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "activated_at") private Instant activatedAt;
    @Column(name = "suspended_at") private Instant suspendedAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "expired_at") private Instant expiredAt;
    @Column(name = "security_revision", nullable = false) private long securityRevision;
    @Version @Column(nullable = false) private long version;
}
