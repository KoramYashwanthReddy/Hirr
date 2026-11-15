package com.hyrrapp.common.resilience.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * Entity persisting immutable audit trail of resilience lifecycle events (Module 108).
 */
@Entity
@Table(name = "support_resilience_events")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportResilienceEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "dependency_id", nullable = false, length = 64)
    private String dependencyId;

    @Column(name = "failure_type", length = 64)
    private String failureType;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "details", length = 1000)
    private String details;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "actor", nullable = false, length = 128)
    @Builder.Default
    private String actor = "system";

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
    }
}

