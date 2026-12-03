package com.hyrrapp.common.iam.remediation;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.remediation.RemediationModels.*;

@Entity
@Table(name = "iam_remediation_cases")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemediationCaseEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "case_code", nullable = false, unique = true, length = 64) private String caseCode;
    @Enumerated(EnumType.STRING) @Column(name = "source_type", nullable = false, length = 32) private RemediationSourceType sourceType;
    @Column(name = "source_record_id") private Long sourceRecordId;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private GovernanceScopeType scopeType;
    @Enumerated(EnumType.STRING) @Column(name = "target_type", nullable = false, length = 24) private TargetType targetType;
    @Column(name = "target_record_id") private Long targetRecordId;
    @Column(name = "canonical_identifier", nullable = false, length = 180) private String canonicalIdentifier;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private SeverityLevel severity;
    @Column(name = "owner_id") private Long ownerId;
    @Column(name = "plan_summary", length = 500) private String planSummary;
    @Column(name = "plan_approved_by") private Long planApprovedBy;
    @Column(name = "plan_approved_at") private Instant planApprovedAt;
    @Column(name = "executed_by") private Long executedBy;
    @Column(name = "executed_at") private Instant executedAt;
    @Column(name = "verified_by") private Long verifiedBy;
    @Column(name = "verified_at") private Instant verifiedAt;
    @Column(name = "due_at", nullable = false) private Instant dueAt;
    @Column(name = "escalated_at") private Instant escalatedAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) @Builder.Default private RemediationCaseStatus status = RemediationCaseStatus.OPEN;
    @Column(name = "residual_risk_notes", length = 500) private String residualRiskNotes;
    @Column(name = "reopen_count", nullable = false) @Builder.Default private int reopenCount = 0;
    @Column(name = "snapshot_security_revision", nullable = false) @Builder.Default private long snapshotSecurityRevision = 0L;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
