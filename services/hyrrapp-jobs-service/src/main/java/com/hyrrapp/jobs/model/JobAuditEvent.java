package com.hyrrapp.jobs.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Immutable audit trail for job lifecycle operations, state transitions,
 * edits, and administrative actions.
 */
@Entity
@Table(name = "job_audit_events", indexes = {
        @Index(name = "idx_audit_job_id", columnList = "job_id"),
        @Index(name = "idx_audit_company_id", columnList = "company_id"),
        @Index(name = "idx_audit_timestamp", columnList = "timestamp")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_role", nullable = false, length = 50)
    private String actorRole;

    @Column(nullable = false, length = 50)
    private String action; // CREATED, UPDATED, STATUS_CHANGED, PUBLISHED, PAUSED, CLOSED, ARCHIVED

    @Column(name = "from_status", length = 30)
    private String fromStatus;

    @Column(name = "to_status", length = 30)
    private String toStatus;

    @Column(length = 500)
    private String reason;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(nullable = false, updatable = false)
    private Instant timestamp;

    @PrePersist
    protected void onCreate() {
        if (timestamp == null) {
            timestamp = Instant.now();
        }
    }
}
