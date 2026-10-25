package com.hyrrapp.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "recommendation_metric_aggregates", uniqueConstraints = {
        @UniqueConstraint(name = "uk_rec_metric_ver_window", columnNames = {"algorithm_version", "reporting_window"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationMetricAggregate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "algorithm_version", nullable = false, length = 50)
    private String algorithmVersion;

    @Column(name = "reporting_window", nullable = false, length = 30)
    private String reportingWindow; // e.g. "7d", "30d", "90d", "all-time"

    @Column(name = "total_generated", nullable = false)
    @Builder.Default
    private long totalGenerated = 0;

    @Column(name = "total_delivered", nullable = false)
    @Builder.Default
    private long totalDelivered = 0;

    @Column(name = "unique_viewed", nullable = false)
    @Builder.Default
    private long uniqueViewed = 0;

    @Column(name = "saved_count", nullable = false)
    @Builder.Default
    private long savedCount = 0;

    @Column(name = "apply_starts", nullable = false)
    @Builder.Default
    private long applyStarts = 0;

    @Column(name = "applications_submitted", nullable = false)
    @Builder.Default
    private long applicationsSubmitted = 0;

    @Column(name = "delivery_rate", nullable = false)
    @Builder.Default
    private Double deliveryRate = 0.0;

    @Column(name = "view_rate", nullable = false)
    @Builder.Default
    private Double viewRate = 0.0;

    @Column(name = "save_rate", nullable = false)
    @Builder.Default
    private Double saveRate = 0.0;

    @Column(name = "application_conversion_rate", nullable = false)
    @Builder.Default
    private Double applicationConversionRate = 0.0;

    @Column(name = "calculated_at", nullable = false)
    private LocalDateTime calculatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        calculatedAt = LocalDateTime.now();
    }
}
