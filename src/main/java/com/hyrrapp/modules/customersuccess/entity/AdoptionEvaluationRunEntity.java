package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_adoption_evaluation_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdoptionEvaluationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    @Column(name = "run_type", nullable = false, length = 32)
    @Builder.Default
    private String runType = "SCHEDULED"; // SCHEDULED, MANUAL

    @Column(name = "total_companies_evaluated", nullable = false)
    @Builder.Default
    private Integer totalCompaniesEvaluated = 0;

    @Column(name = "recommendations_generated", nullable = false)
    @Builder.Default
    private Integer recommendationsGenerated = 0;

    @Column(name = "failures_count", nullable = false)
    @Builder.Default
    private Integer failuresCount = 0;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "SUCCESS"; // SUCCESS, PARTIAL, FAILED

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "run_summary", columnDefinition = "TEXT")
    private String runSummary;
}

