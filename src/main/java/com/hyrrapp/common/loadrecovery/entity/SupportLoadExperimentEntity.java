package com.hyrrapp.common.loadrecovery.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_load_test_experiments")
public class SupportLoadExperimentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "experiment_id", nullable = false, unique = true, length = 64)
    private String experimentId;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "experiment_type", nullable = false, length = 64)
    private String experimentType;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "workload_profile", nullable = false, length = 64)
    private String workloadProfile;

    @Column(name = "virtual_users", nullable = false)
    private Integer virtualUsers;

    @Column(name = "duration_seconds", nullable = false)
    private Integer durationSeconds;

    @Column(name = "total_requests", nullable = false)
    private Long totalRequests;

    @Column(name = "successful_requests", nullable = false)
    private Long successfulRequests;

    @Column(name = "failed_requests", nullable = false)
    private Long failedRequests;

    @Column(name = "throughput_rps", nullable = false)
    private Double throughputRps;

    @Column(name = "p50_latency_ms", nullable = false)
    private Double p50LatencyMs;

    @Column(name = "p95_latency_ms", nullable = false)
    private Double p95LatencyMs;

    @Column(name = "p99_latency_ms", nullable = false)
    private Double p99LatencyMs;

    @Column(name = "error_rate", nullable = false)
    private Double errorRate;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;
}

