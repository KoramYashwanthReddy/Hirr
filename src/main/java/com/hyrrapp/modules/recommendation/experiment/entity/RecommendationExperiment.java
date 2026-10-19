package com.hyrrapp.modules.recommendation.experiment.entity;

import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentMetricType;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentStatus;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Master entity for Module 25: Recommendation Experiments and A/B Testing.
 */
@Entity
@Table(
        name = "recommendation_experiments",
        indexes = {
                @Index(name = "idx_rec_exp_status_cat", columnList = "status, category"),
                @Index(name = "idx_rec_exp_company", columnList = "company_id"),
                @Index(name = "idx_rec_exp_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationExperiment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "experiment_key", nullable = false, unique = true, length = 100)
    private String experimentKey;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "hypothesis", columnDefinition = "TEXT")
    private String hypothesis;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 50)
    private RecommendationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private ExperimentStatus status = ExperimentStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_type", nullable = false, length = 30)
    @Builder.Default
    private ExperimentalUnitType unitType = ExperimentalUnitType.USER;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_metric", nullable = false, length = 50)
    @Builder.Default
    private ExperimentMetricType primaryMetric = ExperimentMetricType.CLICK_THROUGH_RATE;

    @Column(name = "secondary_metrics", length = 255)
    private String secondaryMetrics;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "target_audience", length = 100)
    @Builder.Default
    private String targetAudience = "ALL";

    @Column(name = "min_sample_size", nullable = false)
    @Builder.Default
    private Integer minSampleSize = 100;

    @Column(name = "confidence_threshold", nullable = false)
    @Builder.Default
    private Double confidenceThreshold = 0.95;

    @Column(name = "p95_latency_threshold_ms", nullable = false)
    @Builder.Default
    private Double p95LatencyThresholdMs = 150.0;

    @Column(name = "max_error_rate_threshold", nullable = false)
    @Builder.Default
    private Double maxErrorRateThreshold = 0.05;

    @Column(name = "max_dismissal_rate_threshold", nullable = false)
    @Builder.Default
    private Double maxDismissalRateThreshold = 0.20;

    @Column(name = "configuration_version", nullable = false)
    @Builder.Default
    private Integer configurationVersion = 1;

    @Column(name = "start_date")
    private LocalDateTime startDate;

    @Column(name = "end_date")
    private LocalDateTime endDate;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "experiment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ExperimentVariant> variants = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
