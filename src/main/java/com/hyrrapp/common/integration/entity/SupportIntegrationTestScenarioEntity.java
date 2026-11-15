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
@Table(name = "support_integration_test_scenarios")
public class SupportIntegrationTestScenarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "scenario_id", nullable = false, unique = true, length = 64)
    private String scenarioId;

    @Column(name = "suite_id", nullable = false, length = 64)
    private String suiteId;

    @Column(name = "integration_boundary", nullable = false, length = 64)
    private String integrationBoundary;

    @Column(name = "scenario_name", nullable = false, length = 128)
    private String scenarioName;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "request_payload", columnDefinition = "TEXT")
    private String requestPayload;

    @Column(name = "expected_outcome", columnDefinition = "TEXT")
    private String expectedOutcome;

    @Column(name = "actual_outcome", columnDefinition = "TEXT")
    private String actualOutcome;

    @Column(name = "assertions_passed", nullable = false)
    private Integer assertionsPassed;

    @Column(name = "assertions_failed", nullable = false)
    private Integer assertionsFailed;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;
}

