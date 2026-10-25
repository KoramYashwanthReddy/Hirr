package com.hyrrapp.common.saga;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Durable tracking of an individual step's local transaction and compensation state (Module 17).
 */
@Entity
@Table(
        name = "saga_step_executions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_saga_step_seq", columnNames = {"saga_id", "step_sequence"}),
                @UniqueConstraint(name = "uk_saga_step_idempotency", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_saga_step_saga_id", columnList = "saga_id"),
                @Index(name = "idx_saga_step_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class SagaStepExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "saga_id", nullable = false, length = 100, updatable = false)
    private String sagaId;

    @Column(name = "step_name", nullable = false, length = 100, updatable = false)
    private String stepName;

    @Column(name = "step_sequence", nullable = false, updatable = false)
    private Integer stepSequence;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private SagaStepStatus status = SagaStepStatus.PENDING;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "idempotency_key", nullable = false, length = 150, unique = true, updatable = false)
    private String idempotencyKey;

    @Column(name = "step_result", columnDefinition = "TEXT")
    private String stepResult;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "compensation_attempt_count", nullable = false)
    @Builder.Default
    private Integer compensationAttemptCount = 0;

    @Column(name = "compensation_result", columnDefinition = "TEXT")
    private String compensationResult;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = SagaStepStatus.PENDING;
        }
        if (this.attemptCount == null) {
            this.attemptCount = 0;
        }
        if (this.compensationAttemptCount == null) {
            this.compensationAttemptCount = 0;
        }
    }
}
