package com.hyrrapp.common.performance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_performance_slos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPerformanceSloEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slo_id", nullable = false, unique = true, length = 64)
    private String sloId;

    @Column(name = "endpoint_pattern", nullable = false, length = 255)
    private String endpointPattern;

    @Column(name = "operation_category", nullable = false, length = 64)
    private String operationCategory;

    @Column(name = "target_median_ms", nullable = false)
    private Integer targetMedianMs;

    @Column(name = "target_p95_ms", nullable = false)
    private Integer targetP95Ms;

    @Column(name = "target_p99_ms", nullable = false)
    private Integer targetP99Ms;

    @Column(name = "max_error_rate_percent", nullable = false)
    private Double maxErrorRatePercent;

    @Column(name = "measurement_window_minutes", nullable = false)
    private Integer measurementWindowMinutes;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @Column(name = "updated_by", nullable = false, length = 128)
    private String updatedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (updatedAt == null) updatedAt = OffsetDateTime.now();
        if (enabled == null) enabled = true;
        if (createdBy == null) createdBy = "system";
        if (updatedBy == null) updatedBy = "system";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

