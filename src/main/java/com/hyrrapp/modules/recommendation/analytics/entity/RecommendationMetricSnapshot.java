package com.hyrrapp.modules.recommendation.analytics.entity;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Daily persistent snapshot of recommendation system quality, engagement, and performance metrics.
 * Provides sub-millisecond historical analytics and trending without full-table log scans.
 */
@Entity
@Table(
        name = "recommendation_metric_snapshots",
        indexes = {
                @Index(name = "idx_rec_snap_date_cat", columnList = "snapshot_date, category"),
                @Index(name = "idx_rec_snap_company_date", columnList = "company_id, snapshot_date"),
                @Index(name = "idx_rec_snap_ranking_version", columnList = "ranking_version, snapshot_date")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationMetricSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "category", nullable = false, length = 50)
    private String category; // e.g. "ALL", "JOBS", "CANDIDATES"

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "ranking_version", length = 50)
    private String rankingVersion;

    @Column(name = "total_impressions")
    @Builder.Default
    private Long totalImpressions = 0L;

    @Column(name = "unique_users_exposed")
    @Builder.Default
    private Long uniqueUsersExposed = 0L;

    @Column(name = "attributed_clicks")
    @Builder.Default
    private Long attributedClicks = 0L;

    @Column(name = "attributed_saves")
    @Builder.Default
    private Long attributedSaves = 0L;

    @Column(name = "attributed_dismissals")
    @Builder.Default
    private Long attributedDismissals = 0L;

    @Column(name = "attributed_applications")
    @Builder.Default
    private Long attributedApplications = 0L;

    @Column(name = "attributed_interviews")
    @Builder.Default
    private Long attributedInterviews = 0L;

    @Column(name = "ctr")
    @Builder.Default
    private Double ctr = 0.0;

    @Column(name = "save_rate")
    @Builder.Default
    private Double saveRate = 0.0;

    @Column(name = "dismissal_rate")
    @Builder.Default
    private Double dismissalRate = 0.0;

    @Column(name = "application_rate")
    @Builder.Default
    private Double applicationRate = 0.0;

    @Column(name = "precision_at_k")
    @Builder.Default
    private Double precisionAtK = 0.0;

    @Column(name = "mrr")
    @Builder.Default
    private Double mrr = 0.0;

    @Column(name = "ndcg_at_k")
    @Builder.Default
    private Double ndcgAtK = 0.0;

    @Column(name = "catalog_coverage")
    @Builder.Default
    private Double catalogCoverage = 0.0;

    @Column(name = "intra_list_diversity")
    @Builder.Default
    private Double intraListDiversity = 0.0;

    @Column(name = "freshness_rate_7d")
    @Builder.Default
    private Double freshnessRate7d = 0.0;

    @Column(name = "avg_latency_ms")
    @Builder.Default
    private Double avgLatencyMs = 0.0;

    @Column(name = "cache_hit_rate")
    @Builder.Default
    private Double cacheHitRate = 0.0;

    @Enumerated(EnumType.STRING)
    @Column(name = "sample_status", length = 30)
    @Builder.Default
    private SampleStatus sampleStatus = SampleStatus.SUFFICIENT;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
