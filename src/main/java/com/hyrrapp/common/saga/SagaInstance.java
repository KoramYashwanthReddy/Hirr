package com.hyrrapp.common.saga;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Durable persistence entity tracking top-level distributed Saga workflow state (Module 17).
 */
@Entity
@Table(
        name = "saga_instances",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_saga_instance_id", columnNames = {"saga_id"})
        },
        indexes = {
                @Index(name = "idx_saga_status_claim", columnList = "status, claim_until"),
                @Index(name = "idx_saga_type_created", columnList = "saga_type, created_at"),
                @Index(name = "idx_saga_tenant_status", columnList = "tenant_id, status"),
                @Index(name = "idx_saga_correlation", columnList = "correlation_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class SagaInstance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "saga_id", nullable = false, length = 100, updatable = false)
    private String sagaId;

    @Column(name = "saga_type", nullable = false, length = 100, updatable = false)
    private String sagaType;

    @Column(name = "saga_version", nullable = false, updatable = false)
    @Builder.Default
    private Integer sagaVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private SagaStatus status = SagaStatus.PENDING;

    @Column(name = "current_step_index", nullable = false)
    @Builder.Default
    private Integer currentStepIndex = 0;

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "causation_id", length = 128)
    private String causationId;

    @Column(name = "initiator", length = 150)
    private String initiator;

    @Column(name = "payload", columnDefinition = "TEXT", nullable = false)
    private String payload;

    @Column(name = "current_failure_reason", length = 1000)
    private String currentFailureReason;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "claim_token", length = 64)
    private String claimToken;

    @Column(name = "claim_until")
    private LocalDateTime claimUntil;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    private Long version;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.status == null) {
            this.status = SagaStatus.PENDING;
        }
        if (this.currentStepIndex == null) {
            this.currentStepIndex = 0;
        }
        if (this.attemptCount == null) {
            this.attemptCount = 0;
        }
        if (this.sagaVersion == null) {
            this.sagaVersion = 1;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
