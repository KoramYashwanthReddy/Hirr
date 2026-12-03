package com.hyrrapp.common.iam.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;

@Entity
@Table(name = "iam_access_risk_findings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessRiskFindingEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "scan_id", nullable = false) private Long scanId;
    @Column(name = "policy_id") private Long policyId;
    @Column(name = "finding_fingerprint", nullable = false, length = 128) private String findingFingerprint;
    @Enumerated(EnumType.STRING) @Column(name = "risk_category", nullable = false, length = 36) private RiskCategory riskCategory;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16) private RiskSeverity severity;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "target_type", nullable = false, length = 24) private String targetType;
    @Column(name = "source_record_id") private Long sourceRecordId;
    @Column(name = "canonical_identifier", nullable = false, length = 180) private String canonicalIdentifier;
    @Enumerated(EnumType.STRING) @Column(name = "telemetry_status", nullable = false, length = 24) private TelemetryStatus telemetryStatus;
    @Column(name = "evidence_json", nullable = false, columnDefinition = "TEXT") private String evidenceJson;
    @Column(name = "recommended_action", nullable = false, length = 160) private String recommendedAction;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private FindingStatus status;
    @Column(name = "assigned_to_id") private Long assignedToId;
    @Column(name = "approved_by") private Long approvedBy;
    @Column(name = "approved_at") private Instant approvedAt;
    @Column(name = "remediated_by") private Long remediatedBy;
    @Column(name = "remediated_at") private Instant remediatedAt;
    @Column(name = "verified_by") private Long verifiedBy;
    @Column(name = "verified_at") private Instant verifiedAt;
    @Column(name = "resolution_notes", length = 1000) private String resolutionNotes;
    @Column(name = "snapshot_security_revision", nullable = false) @Builder.Default private long snapshotSecurityRevision = 0L;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    @PrePersist void onCreate() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; if (updatedAt == null) updatedAt = now; }
    @PreUpdate void onUpdate() { updatedAt = Instant.now(); }
}
