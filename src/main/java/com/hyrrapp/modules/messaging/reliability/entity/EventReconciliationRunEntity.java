package com.hyrrapp.modules.messaging.reliability.entity;

import com.hyrrapp.modules.messaging.reliability.enums.ReconciliationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "event_reconciliation_runs", indexes = {
        @Index(name = "idx_rec_runs_status", columnList = "status"),
        @Index(name = "idx_rec_runs_started", columnList = "started_at"),
        @Index(name = "idx_rec_runs_tenant", columnList = "tenant_id, started_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventReconciliationRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    @Column(name = "scope", nullable = false, length = 64)
    @Builder.Default
    private String scope = "GLOBAL";

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ReconciliationStatus status = ReconciliationStatus.STARTED;

    @Column(name = "checkpoint_timestamp")
    private LocalDateTime checkpointTimestamp;

    @Column(name = "records_inspected", nullable = false)
    @Builder.Default
    private Long recordsInspected = 0L;

    @Column(name = "consistent_count", nullable = false)
    @Builder.Default
    private Long consistentCount = 0L;

    @Column(name = "inconsistent_count", nullable = false)
    @Builder.Default
    private Long inconsistentCount = 0L;

    @Column(name = "repaired_count", nullable = false)
    @Builder.Default
    private Long repairedCount = 0L;

    @Column(name = "unresolved_count", nullable = false)
    @Builder.Default
    private Long unresolvedCount = 0L;

    @Column(name = "initiated_by", nullable = false, length = 100)
    private String initiatedBy;

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @Column(name = "started_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
}

