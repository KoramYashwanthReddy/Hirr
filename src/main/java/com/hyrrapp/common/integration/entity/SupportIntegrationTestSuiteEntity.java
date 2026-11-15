package com.hyrrapp.common.integration.entity;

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
@Table(name = "support_integration_test_suites")
public class SupportIntegrationTestSuiteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "suite_id", nullable = false, unique = true, length = 64)
    private String suiteId;

    @Column(name = "suite_name", nullable = false, length = 128)
    private String suiteName;

    @Column(name = "target_boundary", nullable = false, length = 64)
    private String targetBoundary;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "total_scenarios", nullable = false)
    private Integer totalScenarios;

    @Column(name = "passed_scenarios", nullable = false)
    private Integer passedScenarios;

    @Column(name = "failed_scenarios", nullable = false)
    private Integer failedScenarios;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;
}

