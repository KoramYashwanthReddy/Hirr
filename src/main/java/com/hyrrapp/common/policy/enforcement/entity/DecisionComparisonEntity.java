package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "iam_decision_comparisons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DecisionComparisonEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "shadow_evaluation_id", length = 64)
    private String shadowEvaluationId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "adapter_id", nullable = false, length = 64)
    private String adapterId;

    @Column(name = "enforcement_point_id", nullable = false, length = 100)
    private String enforcementPointId;

    @Column(name = "legacy_outcome", nullable = false, length = 24)
    private String legacyOutcome;

    @Column(name = "canonical_outcome", nullable = false, length = 24)
    private String canonicalOutcome;

    @Column(name = "classification", nullable = false, length = 40)
    private String classification;

    @Column(name = "comparability_status", nullable = false, length = 32)
    private String comparabilityStatus;

    @Column(name = "obligation_discrepancy", nullable = false)
    private boolean obligationDiscrepancy;

    @Column(name = "field_discrepancy", nullable = false)
    private boolean fieldDiscrepancy;

    @Column(name = "tenant_discrepancy", nullable = false)
    private boolean tenantDiscrepancy;

    @Column(name = "resource_discrepancy", nullable = false)
    private boolean resourceDiscrepancy;

    @Column(name = "auth_discrepancy", nullable = false)
    private boolean authDiscrepancy;

    @Column(name = "explicit_deny_discrepancy", nullable = false)
    private boolean explicitDenyDiscrepancy;

    @Column(name = "grant_boundary_discrepancy", nullable = false)
    private boolean grantBoundaryDiscrepancy;

    @Column(name = "policy_release_id", length = 64)
    private String policyReleaseId;

    @Column(name = "security_revision", nullable = false)
    @Builder.Default
    private Long securityRevision = 0L;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "evidence_digest", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String evidenceDigest;

    @Column(name = "reproduced_simulation_id", length = 64)
    private String reproducedSimulationId;

    @Column(name = "compared_at", nullable = false)
    @Builder.Default
    private Instant comparedAt = Instant.now();
}
