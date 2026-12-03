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
@Table(name = "iam_shadow_evaluations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShadowEvaluationEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "correlation_id", nullable = false, length = 120)
    private String correlationId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "adapter_id", nullable = false, length = 64)
    private String adapterId;

    @Column(name = "enforcement_point_id", nullable = false, length = 100)
    private String enforcementPointId;

    @Column(name = "resource_type", nullable = false, length = 80)
    private String resourceType;

    @Column(name = "action_name", nullable = false, length = 80)
    private String actionName;

    @Column(name = "legacy_outcome", nullable = false, length = 24)
    private String legacyOutcome;

    @Column(name = "canonical_outcome", nullable = false, length = 24)
    private String canonicalOutcome;

    @Column(name = "completeness", nullable = false, length = 32)
    private String completeness;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "legacy_obligations_json", nullable = false)
    private String legacyObligationsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "canonical_obligations_json", nullable = false)
    private String canonicalObligationsJson;

    @Column(name = "policy_release_id", length = 64)
    private String policyReleaseId;

    @Column(name = "policy_revision", nullable = false)
    @Builder.Default
    private Long policyRevision = 0L;

    @Column(name = "legacy_version", nullable = false, length = 32)
    private String legacyVersion;

    @Column(name = "evaluator_version", nullable = false, length = 32)
    private String evaluatorVersion;

    @Column(name = "adapter_version", nullable = false, length = 32)
    private String adapterVersion;

    @Column(name = "sampled", nullable = false)
    @Builder.Default
    private boolean sampled = false;

    @Column(name = "isolation_verified", nullable = false)
    @Builder.Default
    private boolean isolationVerified = true;

    @Column(name = "evaluated_at", nullable = false)
    @Builder.Default
    private Instant evaluatedAt = Instant.now();
}
