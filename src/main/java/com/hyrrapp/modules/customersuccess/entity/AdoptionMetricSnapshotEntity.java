package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_adoption_metric_snapshots")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdoptionMetricSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "snapshot_id", nullable = false, unique = true, length = 64)
    private String snapshotId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "metric_key", nullable = false, length = 64)
    private String metricKey;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Column(name = "metric_value", nullable = false)
    private Double metricValue;

    @Column(name = "calculation_version", nullable = false)
    @Builder.Default
    private Integer calculationVersion = 1;

    @Column(name = "calculated_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime calculatedAt = LocalDateTime.now();
}

