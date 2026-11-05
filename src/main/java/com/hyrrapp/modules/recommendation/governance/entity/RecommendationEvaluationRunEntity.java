package com.hyrrapp.modules.recommendation.governance.entity;

import com.hyrrapp.modules.recommendation.governance.enums.EvaluationScope;
import com.hyrrapp.modules.recommendation.governance.enums.EvaluationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent record of a reproducible recommendation quality evaluation run (Module 32).
 */
@Entity
@Table(
        name = "recommendation_evaluation_runs",
        indexes = {
                @Index(name = "idx_rec_eval_run_id", columnList = "evaluation_id", unique = true),
                @Index(name = "idx_rec_eval_scope_tenant", columnList = "scope, tenant_id"),
                @Index(name = "idx_rec_eval_status_created", columnList = "status, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationEvaluationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_id", nullable = false, unique = true, length = 64)
    private String evaluationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    private EvaluationScope scope;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "metric_definitions_version", nullable = false, length = 32)
    @Builder.Default
    private String metricDefinitionsVersion = "v1.0";

    @Column(name = "recommendation_rule_version", nullable = false, length = 32)
    @Builder.Default
    private String recommendationRuleVersion = "v1.0-deterministic";

    @Column(name = "window_start", nullable = false)
    private LocalDateTime windowStart;

    @Column(name = "window_end", nullable = false)
    private LocalDateTime windowEnd;

    @Column(name = "eligible_records_count", nullable = false)
    private long eligibleRecordsCount;

    @Column(name = "evaluated_records_count", nullable = false)
    private long evaluatedRecordsCount;

    @Column(name = "excluded_records_count", nullable = false)
    private long excludedRecordsCount;

    @Column(name = "feedback_coverage_rate", nullable = false)
    private double feedbackCoverageRate;

    @Column(name = "positive_feedback_rate", nullable = false)
    private double positiveFeedbackRate;

    @Column(name = "dismissal_rate", nullable = false)
    private double dismissalRate;

    @Column(name = "action_rate", nullable = false)
    private double actionRate;

    @Column(name = "stale_recommendation_rate", nullable = false)
    private double staleRecommendationRate;

    @Column(name = "explanation_completeness_rate", nullable = false)
    private double explanationCompletenessRate;

    @Column(name = "data_quality_failure_rate", nullable = false)
    private double dataQualityFailureRate;

    @Column(name = "duplicate_recommendation_rate", nullable = false)
    private double duplicateRecommendationRate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private EvaluationStatus status = EvaluationStatus.COMPLETED;

    @Column(name = "execution_summary", length = 1000)
    private String executionSummary;

    @Column(name = "triggered_by", length = 100)
    private String triggeredBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.completedAt == null) {
            this.completedAt = LocalDateTime.now();
        }
    }
}

