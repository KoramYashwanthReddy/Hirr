package com.hyrrapp.modules.fraudring.entity;

import com.hyrrapp.modules.fraudring.model.AnalysisRunStatus;
import com.hyrrapp.modules.fraudring.model.AnalysisRunTrigger;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_ring_analysis_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingAnalysisRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_reference", nullable = false, unique = true, length = 64)
    private String runReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 32)
    @Builder.Default
    private AnalysisRunTrigger triggerType = AnalysisRunTrigger.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private AnalysisRunStatus status = AnalysisRunStatus.STARTED;

    @Column(name = "nodes_evaluated", nullable = false)
    @Builder.Default
    private Integer nodesEvaluated = 0;

    @Column(name = "edges_evaluated", nullable = false)
    @Builder.Default
    private Integer edgesEvaluated = 0;

    @Column(name = "clusters_found", nullable = false)
    @Builder.Default
    private Integer clustersFound = 0;

    @Column(name = "duration_ms", nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "triggered_by_user_id")
    private Long triggeredByUserId;

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}

