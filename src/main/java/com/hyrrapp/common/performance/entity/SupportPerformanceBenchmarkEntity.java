package com.hyrrapp.common.performance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_performance_benchmarks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPerformanceBenchmarkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "benchmark_id", nullable = false, unique = true, length = 64)
    private String benchmarkId;

    @Column(name = "workload_profile", nullable = false, length = 64)
    private String workloadProfile;

    @Column(name = "target_endpoint", nullable = false, length = 255)
    private String targetEndpoint;

    @Column(name = "concurrency_level", nullable = false)
    private Integer concurrencyLevel;

    @Column(name = "total_requests", nullable = false)
    private Integer totalRequests;

    @Column(name = "successful_requests", nullable = false)
    private Integer successfulRequests;

    @Column(name = "failed_requests", nullable = false)
    private Integer failedRequests;

    @Column(name = "latency_median_ms", nullable = false)
    private Double latencyMedianMs;

    @Column(name = "latency_p95_ms", nullable = false)
    private Double latencyP95Ms;

    @Column(name = "latency_p99_ms", nullable = false)
    private Double latencyP99Ms;

    @Column(name = "throughput_rps", nullable = false)
    private Double throughputRps;

    @Column(name = "cpu_utilization_percent", nullable = false)
    private Double cpuUtilizationPercent;

    @Column(name = "memory_utilization_percent", nullable = false)
    private Double memoryUtilizationPercent;

    @Column(name = "connection_pool_active", nullable = false)
    private Integer connectionPoolActive;

    @Column(name = "slo_met", nullable = false)
    private Boolean sloMet;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (executedBy == null) executedBy = "system";
        if (sloMet == null) sloMet = true;
    }
}

