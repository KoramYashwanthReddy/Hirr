package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "iam_enforcement_discrepancies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnforcementDiscrepancyEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "dedup_key", nullable = false, unique = true, length = 200)
    private String dedupKey;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "adapter_id", nullable = false, length = 64)
    private String adapterId;

    @Column(name = "enforcement_point_id", nullable = false, length = 100)
    private String enforcementPointId;

    @Column(name = "classification", nullable = false, length = 64)
    private String classification;

    @Column(name = "severity", nullable = false, length = 24)
    private String severity;

    @Column(name = "lifecycle_state", nullable = false, length = 40)
    private String lifecycleState;

    @Column(name = "baseline_outcome", nullable = false, length = 24)
    private String baselineOutcome;

    @Column(name = "canonical_outcome", nullable = false, length = 24)
    private String canonicalOutcome;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "changed_restrictions_json", nullable = false)
    private String changedRestrictionsJson;

    @Column(name = "policy_release_id", length = 64)
    private String policyReleaseId;

    @Column(name = "security_revision", nullable = false)
    @Builder.Default
    private Long securityRevision = 0L;

    @Column(name = "owner_id", length = 120)
    private String ownerId;

    @Column(name = "remediation_evidence", length = 1000)
    private String remediationEvidence;

    @Column(name = "intentional_approval_actor", length = 160)
    private String intentionalApprovalActor;

    @Column(name = "intentional_justification", length = 500)
    private String intentionalJustification;

    @Column(name = "occurrence_count", nullable = false)
    @Builder.Default
    private Long occurrenceCount = 1L;

    @Column(name = "detected_at", nullable = false)
    @Builder.Default
    private Instant detectedAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
