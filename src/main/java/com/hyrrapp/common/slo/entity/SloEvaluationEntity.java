package com.hyrrapp.common.slo.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_slo_evaluations")
public class SloEvaluationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_id", nullable = false, unique = true, length = 64)
    private String evaluationId;

    @Column(name = "slo_id", nullable = false, length = 64)
    private String sloId;

    @Column(name = "evaluation_window_minutes", nullable = false)
    @Builder.Default
    private Integer evaluationWindowMinutes = 60;

    @Column(name = "total_eligible_events", nullable = false)
    @Builder.Default
    private Long totalEligibleEvents = 0L;

    @Column(name = "successful_events", nullable = false)
    @Builder.Default
    private Long successfulEvents = 0L;

    @Column(name = "bad_events", nullable = false)
    @Builder.Default
    private Long badEvents = 0L;

    @Column(name = "observed_sli_percentage", precision = 6, scale = 3)
    private BigDecimal observedSliPercentage;

    @Column(name = "target_slo_percentage", nullable = false, precision = 6, scale = 3)
    private BigDecimal targetSloPercentage;

    @Column(name = "allowed_bad_events", nullable = false)
    @Builder.Default
    private Long allowedBadEvents = 0L;

    @Column(name = "budget_consumed_percentage", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal budgetConsumedPercentage = BigDecimal.ZERO;

    @Column(name = "remaining_budget_percentage", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal remainingBudgetPercentage = new BigDecimal("100.00");

    @Column(name = "burn_rate", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal burnRate = BigDecimal.ZERO;

    @Column(name = "reliability_state", nullable = false, length = 32)
    @Builder.Default
    private String reliabilityState = "HEALTHY"; // HEALTHY, AT_RISK, BUDGET_EXHAUSTED, INSUFFICIENT_DATA, EVALUATION_FAILED, DISABLED

    @Column(name = "evidence_checksum_sha256", nullable = false, length = 64)
    private String evidenceChecksumSha256;

    @Column(name = "evaluated_at", nullable = false)
    @Builder.Default
    private Instant evaluatedAt = Instant.now();
}

