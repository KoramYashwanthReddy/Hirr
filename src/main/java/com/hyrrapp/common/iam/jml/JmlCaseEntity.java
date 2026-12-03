package com.hyrrapp.common.iam.jml;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.jml.JmlModels.*;

@Entity
@Table(name = "iam_jml_cases")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JmlCaseEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Enumerated(EnumType.STRING) @Column(name = "case_type", nullable = false, length = 20) private JmlCaseType caseType;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "requester_id", nullable = false) private Long requesterId;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private JmlScopeType scopeType;
    @Enumerated(EnumType.STRING) @Column(name = "identity_category", nullable = false, length = 32) private IdentityCategory identityCategory;
    @Column(length = 120) private String department;
    @Column(length = 120) private String team;
    @Column(length = 120) private String workspace;
    @Column(name = "current_roles_json", nullable = false, columnDefinition = "TEXT") @Builder.Default private String currentRolesJson = "[]";
    @Column(name = "proposed_roles_json", nullable = false, columnDefinition = "TEXT") @Builder.Default private String proposedRolesJson = "[]";
    @Column(name = "current_permissions_json", nullable = false, columnDefinition = "TEXT") @Builder.Default private String currentPermissionsJson = "[]";
    @Column(name = "proposed_permissions_json", nullable = false, columnDefinition = "TEXT") @Builder.Default private String proposedPermissionsJson = "[]";
    @Column(name = "removed_roles_json", nullable = false, columnDefinition = "TEXT") @Builder.Default private String removedRolesJson = "[]";
    @Column(name = "removed_permissions_json", nullable = false, columnDefinition = "TEXT") @Builder.Default private String removedPermissionsJson = "[]";
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24) private JmlCaseStatus status;
    @Column(name = "effective_at", nullable = false) private Instant effectiveAt;
    @Column(name = "approved_by") private Long approvedBy;
    @Column(name = "approved_at") private Instant approvedAt;
    @Column(name = "approval_reference", length = 160) private String approvalReference;
    @Column(name = "executed_at") private Instant executedAt;
    @Column(name = "verified_by") private Long verifiedBy;
    @Column(name = "verified_at") private Instant verifiedAt;
    @Column(name = "reassignment_target_id") private Long reassignmentTargetId;
    @Column(nullable = false, length = 500) private String justification;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
    @Column(name = "event_sequence", nullable = false) @Builder.Default private long eventSequence = 1L;
    @Column(name = "security_revision", nullable = false) @Builder.Default private long securityRevision = 0L;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
