package com.hyrrapp.modules.recommendation.governance.entity;

import com.hyrrapp.modules.recommendation.governance.enums.OperationalGroupDimension;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Record of an operational disparity fairness assessment (Module 32).
 * Strictly examines non-sensitive operational segments (e.g., job categories, experience bands)
 * with zero demographic profiling or sensitive attribute inference.
 */
@Entity
@Table(
        name = "recommendation_fairness_assessments",
        indexes = {
                @Index(name = "idx_rec_fairness_assessment_id", columnList = "assessment_id", unique = true),
                @Index(name = "idx_rec_fairness_eval_run", columnList = "evaluation_run_id"),
                @Index(name = "idx_rec_fairness_dimension", columnList = "operational_group_dimension, operational_group_value")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationFairnessAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 64)
    private String assessmentId;

    @Column(name = "evaluation_run_id", length = 64)
    private String evaluationRunId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "methodology_version", nullable = false, length = 32)
    @Builder.Default
    private String methodologyVersion = "v1.0-operational-disparity";

    @Enumerated(EnumType.STRING)
    @Column(name = "operational_group_dimension", nullable = false, length = 40)
    private OperationalGroupDimension operationalGroupDimension;

    @Column(name = "operational_group_value", nullable = false, length = 100)
    private String operationalGroupValue;

    @Column(name = "eligible_count", nullable = false)
    private long eligibleCount;

    @Column(name = "evaluated_count", nullable = false)
    private long evaluatedCount;

    @Column(name = "action_rate", nullable = false)
    private double actionRate;

    @Column(name = "dismissal_rate", nullable = false)
    private double dismissalRate;

    @Column(name = "stale_rate", nullable = false)
    private double staleRate;

    @Column(name = "explanation_completeness_rate", nullable = false)
    private double explanationCompletenessRate;

    @Column(name = "disparity_index", nullable = false)
    private double disparityIndex;

    @Column(name = "findings_summary", length = 1000)
    private String findingsSummary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}

