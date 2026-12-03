package com.hyrrapp.common.iam.remediation;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.remediation.RemediationModels.*;

@Entity
@Table(name = "iam_governance_exceptions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceExceptionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "exception_code", nullable = false, unique = true, length = 64) private String exceptionCode;
    @Column(name = "remediation_case_id") private Long remediationCaseId;
    @Column(name = "policy_reference", nullable = false, length = 120) private String policyReference;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private GovernanceScopeType scopeType;
    @Enumerated(EnumType.STRING) @Column(name = "target_type", nullable = false, length = 24) private TargetType targetType;
    @Column(name = "canonical_identifier", nullable = false, length = 180) private String canonicalIdentifier;
    @Column(name = "resource_scope", nullable = false, length = 180) private String resourceScope;
    @Column(name = "requester_id", nullable = false) private Long requesterId;
    @Column(name = "business_justification", nullable = false, length = 500) private String businessJustification;
    @Column(name = "compensating_control", nullable = false, length = 500) private String compensatingControl;
    @Column(name = "evidence_reference", nullable = false, length = 180) private String evidenceReference;
    @Enumerated(EnumType.STRING) @Column(name = "risk_level", nullable = false, length = 16) private SeverityLevel riskLevel;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) @Builder.Default private ExceptionStatus status = ExceptionStatus.REQUESTED;
    @Column(name = "approved_by") private Long approvedBy;
    @Column(name = "approved_at") private Instant approvedAt;
    @Column(name = "revoked_by") private Long revokedBy;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "revocation_reason", length = 300) private String revocationReason;
    @Column(name = "effective_from", nullable = false) private Instant effectiveFrom;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "reassessment_due_at") private Instant reassessmentDueAt;
    @Column(name = "renewal_count", nullable = false) @Builder.Default private int renewalCount = 0;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
