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

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "iam_enforcement_verification_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnforcementVerificationRunEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "scope", nullable = false, length = 64)
    private String scope;

    @Column(name = "domain_id", length = 80)
    private String domainId;

    @Column(name = "readiness_decision", nullable = false, length = 24)
    private String readinessDecision;

    @Column(name = "pg_verified", nullable = false)
    @Builder.Default
    private boolean pgVerified = false;

    @Column(name = "redis_verified", nullable = false)
    @Builder.Default
    private boolean redisVerified = false;

    @Column(name = "parity_coverage_pct", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal parityCoveragePct = BigDecimal.ZERO;

    @Column(name = "unresolved_critical_count", nullable = false)
    @Builder.Default
    private int unresolvedCriticalCount = 0;

    @Column(name = "unresolved_high_count", nullable = false)
    @Builder.Default
    private int unresolvedHighCount = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence_json", nullable = false)
    private String evidenceJson;

    @Column(name = "executed_by", nullable = false, length = 160)
    private String executedBy;

    @Column(name = "executed_at", nullable = false)
    @Builder.Default
    private Instant executedAt = Instant.now();
}
