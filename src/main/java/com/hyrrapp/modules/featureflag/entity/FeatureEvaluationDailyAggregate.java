package com.hyrrapp.modules.featureflag.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "feature_evaluation_daily_aggregates", uniqueConstraints = {
        @UniqueConstraint(name = "uk_feature_eval_agg", columnNames = {"bucket_date", "feature_key", "environment_key", "company_id"})
}, indexes = {
        @Index(name = "idx_eval_agg_date", columnList = "bucket_date"),
        @Index(name = "idx_eval_agg_feature_date", columnList = "feature_key, bucket_date"),
        @Index(name = "idx_eval_agg_env_date", columnList = "environment_key, bucket_date"),
        @Index(name = "idx_eval_agg_company_date", columnList = "company_id, bucket_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureEvaluationDailyAggregate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bucket_date", nullable = false)
    private LocalDate bucketDate;

    @Column(name = "feature_key", nullable = false, length = 100)
    private String featureKey;

    @Column(name = "environment_key", nullable = false, length = 50)
    private String environmentKey;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "total_evaluations", nullable = false)
    @Builder.Default
    private long totalEvaluations = 0L;

    @Column(name = "enabled_evaluations", nullable = false)
    @Builder.Default
    private long enabledEvaluations = 0L;

    @Column(name = "disabled_evaluations", nullable = false)
    @Builder.Default
    private long disabledEvaluations = 0L;

    @Column(name = "error_evaluations", nullable = false)
    @Builder.Default
    private long errorEvaluations = 0L;

    @Column(name = "dependency_failure_evaluations", nullable = false)
    @Builder.Default
    private long dependencyFailureEvaluations = 0L;

    @Column(name = "total_latency_ms", nullable = false)
    @Builder.Default
    private long totalLatencyMs = 0L;

    @Column(name = "min_latency_ms", nullable = false)
    @Builder.Default
    private long minLatencyMs = 0L;

    @Column(name = "max_latency_ms", nullable = false)
    @Builder.Default
    private long maxLatencyMs = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
