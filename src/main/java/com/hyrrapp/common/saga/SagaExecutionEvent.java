package com.hyrrapp.common.saga;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Append-only audit history of distributed Saga state transitions and compensation events (Module 17).
 */
@Entity
@Table(
        name = "saga_execution_events",
        indexes = {
                @Index(name = "idx_saga_event_saga_time", columnList = "saga_id, created_at"),
                @Index(name = "idx_saga_event_type", columnList = "event_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SagaExecutionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "saga_id", nullable = false, length = 100, updatable = false)
    private String sagaId;

    @Column(name = "event_type", nullable = false, length = 60, updatable = false)
    private String eventType;

    @Column(name = "step_name", length = 100)
    private String stepName;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
