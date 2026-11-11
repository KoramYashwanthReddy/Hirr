package com.hyrrapp.modules.fraudgovernance.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_threshold_calibrations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudThresholdCalibrationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "calibration_reference", nullable = false, unique = true, length = 64)
    private String calibrationReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private FraudRuleDefinitionEntity ruleDefinition;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "candidate_threshold_name", nullable = false, length = 128)
    private String candidateThresholdName;

    @Column(name = "baseline_threshold_value", nullable = false)
    private Double baselineThresholdValue;

    @Column(name = "candidate_threshold_value", nullable = false)
    private Double candidateThresholdValue;

    @Column(name = "evaluation_period_days", nullable = false)
    @Builder.Default
    private Integer evaluationPeriodDays = 30;

    @Column(name = "sample_size_evaluated", nullable = false)
    @Builder.Default
    private Integer sampleSizeEvaluated = 0;

    @Column(name = "reviewed_cases_count", nullable = false)
    @Builder.Default
    private Integer reviewedCasesCount = 0;

    @Column(name = "baseline_alerts_count", nullable = false)
    @Builder.Default
    private Integer baselineAlertsCount = 0;

    @Column(name = "candidate_alerts_count", nullable = false)
    @Builder.Default
    private Integer candidateAlertsCount = 0;

    @Column(name = "baseline_fp_rate", nullable = false)
    @Builder.Default
    private Double baselineFpRate = 0.0;

    @Column(name = "candidate_fp_rate", nullable = false)
    @Builder.Default
    private Double candidateFpRate = 0.0;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "COMPLETED";

    @Column(name = "recommendation_summary", columnDefinition = "TEXT")
    private String recommendationSummary;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

