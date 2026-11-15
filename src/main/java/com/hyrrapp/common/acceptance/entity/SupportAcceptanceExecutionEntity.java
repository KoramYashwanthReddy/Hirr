package com.hyrrapp.common.acceptance.entity;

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
@Table(name = "support_acceptance_test_executions")
public class SupportAcceptanceExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, unique = true, length = 64)
    private String executionId;

    @Column(name = "campaign_id", nullable = false, length = 64)
    private String campaignId;

    @Column(name = "dimension", nullable = false, length = 64)
    private String dimension;

    @Column(name = "test_name", nullable = false, length = 128)
    private String testName;

    @Column(name = "target_component", nullable = false, length = 128)
    private String targetComponent;

    @Column(name = "verdict", nullable = false, length = 32)
    private String verdict;

    @Column(name = "measured_metric", length = 128)
    private String measuredMetric;

    @Column(name = "latency_ms", nullable = false)
    private Long latencyMs;

    @Column(name = "expected_behavior", columnDefinition = "TEXT")
    private String expectedBehavior;

    @Column(name = "observed_behavior", columnDefinition = "TEXT")
    private String observedBehavior;

    @Column(name = "evidence_payload", columnDefinition = "TEXT")
    private String evidencePayload;

    @Column(name = "invariant_id", length = 32)
    private String invariantId;

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;
}

