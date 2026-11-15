package com.hyrrapp.common.continuity.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_continuity_scenarios")
public class ContinuityScenarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "scenario_id", nullable = false, unique = true, length = 64)
    private String scenarioId;

    @Column(name = "scenario_code", nullable = false, unique = true, length = 64)
    private String scenarioCode;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "HIGH"; // CRITICAL, HIGH, MEDIUM, LOW

    @Column(name = "recovery_strategy", nullable = false, length = 500)
    private String recoveryStrategy;

    @Column(name = "primary_runbook_id", length = 64)
    private String primaryRunbookId;

    @Column(name = "last_drill_at")
    private Instant lastDrillAt;

    @Column(name = "tested_status", nullable = false, length = 32)
    @Builder.Default
    private String testedStatus = "TESTED"; // TESTED, UNTESTED, FAILED
}
