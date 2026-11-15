package com.hyrrapp.common.resilience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting real-time and override states of dependency circuit breakers (Module 108).
 */
@Entity
@Table(name = "support_resilience_circuit_states")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportResilienceCircuitStateEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dependency_id", nullable = false, unique = true, length = 64)
    private String dependencyId;

    @Column(name = "state", nullable = false, length = 32)
    @Builder.Default
    private String state = "CLOSED";

    @Column(name = "consecutive_failures", nullable = false)
    @Builder.Default
    private Integer consecutiveFailures = 0;

    @Column(name = "total_calls", nullable = false)
    @Builder.Default
    private Long totalCalls = 0L;

    @Column(name = "successful_calls", nullable = false)
    @Builder.Default
    private Long successfulCalls = 0L;

    @Column(name = "failed_calls", nullable = false)
    @Builder.Default
    private Long failedCalls = 0L;

    @Column(name = "rejected_calls", nullable = false)
    @Builder.Default
    private Long rejectedCalls = 0L;

    @Column(name = "last_state_transition_at", nullable = false)
    private OffsetDateTime lastStateTransitionAt;

    @Column(name = "last_failure_at")
    private OffsetDateTime lastFailureAt;

    @Column(name = "last_success_at")
    private OffsetDateTime lastSuccessAt;

    @Column(name = "override_state", length = 32)
    private String overrideState;

    @Column(name = "override_reason", length = 500)
    private String overrideReason;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (lastStateTransitionAt == null) {
            lastStateTransitionAt = OffsetDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

