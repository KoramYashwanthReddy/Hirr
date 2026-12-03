package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;

@Entity
@Table(name = "iam_compliance_assessments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplianceAssessmentEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "assessment_code", nullable = false, unique = true, length = 64) private String assessmentCode;
    @Column(name = "control_id", nullable = false) private Long controlId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "assessor_id", nullable = false) private Long assessorId;
    @Enumerated(EnumType.STRING) @Column(name = "assessment_status", nullable = false, length = 24) private AssessmentStatus assessmentStatus;
    @Enumerated(EnumType.STRING) @Column(name = "effectiveness_result", nullable = false, length = 24) private EffectivenessStatus effectivenessResult;
    @Column(name = "gap_summary", length = 500) private String gapSummary;
    @Column(name = "remediation_plan", length = 500) private String remediationPlan;
    @Column(name = "evidence_snapshot_digest", nullable = false, length = 64) private String evidenceSnapshotDigest;
    @Column(name = "assessed_at", nullable = false) private Instant assessedAt;
    @Column(name = "idempotency_key", length = 120) private String idempotencyKey;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; if (assessedAt == null) assessedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
