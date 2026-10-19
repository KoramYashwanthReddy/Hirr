package com.hyrrapp.modules.billing.metering;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_usage_metrics",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_usage_metric_key", columnNames = {"metric_key"})
        },
        indexes = {
                @Index(name = "idx_usage_metric_key", columnList = "metric_key", unique = true),
                @Index(name = "idx_usage_metric_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageMetricEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_key", nullable = false, unique = true, length = 100)
    private String metricKey;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "measurement_unit", nullable = false, length = 50)
    private String measurementUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "metric_type", nullable = false, length = 50)
    @Builder.Default
    private UsageMetricType metricType = UsageMetricType.EVENT_COUNT;

    @Enumerated(EnumType.STRING)
    @Column(name = "aggregation_method", nullable = false, length = 50)
    @Builder.Default
    private UsageAggregationMethod aggregationMethod = UsageAggregationMethod.SUM;

    @Column(name = "is_billable", nullable = false)
    @Builder.Default
    private Boolean isBillable = true;

    @Column(name = "is_quota_limited", nullable = false)
    @Builder.Default
    private Boolean isQuotaLimited = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private UsageMetricStatus status = UsageMetricStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    public void onPrePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (metricType == null) metricType = UsageMetricType.EVENT_COUNT;
        if (aggregationMethod == null) aggregationMethod = UsageAggregationMethod.SUM;
        if (isBillable == null) isBillable = true;
        if (isQuotaLimited == null) isQuotaLimited = true;
        if (status == null) status = UsageMetricStatus.ACTIVE;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
