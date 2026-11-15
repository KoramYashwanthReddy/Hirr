package com.hyrrapp.modules.support.job.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity(name = "SupportBackgroundJobEntity")
@Table(name = "support_background_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackgroundJobEntity {

    @Id
    @Column(name = "job_id", length = 64)
    private String jobId;

    @Column(name = "job_type", length = 100, nullable = false)
    private String jobType;

    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // QUEUED, SCHEDULED, PROCESSING, RETRY_WAIT, SUCCEEDED, FAILED, DEAD_LETTERED, CANCELLED

    @Column(name = "priority", nullable = false)
    private Integer priority;

    @Column(name = "payload_json", columnDefinition = "TEXT", nullable = false)
    private String payloadJson;

    @Column(name = "payload_checksum", length = 64, nullable = false)
    private String payloadChecksum;

    @Column(name = "idempotency_key", length = 255)
    private String idempotencyKey;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "source_entity_type", length = 64)
    private String sourceEntityType;

    @Column(name = "source_entity_id", length = 64)
    private String sourceEntityId;

    @Column(name = "worker_id", length = 100)
    private String workerId;

    @Column(name = "lease_expiry")
    private Instant leaseExpiry;

    @Column(name = "scheduled_at")
    private Instant scheduledAt;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "terminal_failure_at")
    private Instant terminalFailureAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private Integer maxAttempts;

    @Column(name = "last_error_category", length = 64)
    private String lastErrorCategory;

    @Column(name = "safe_error_summary", length = 500)
    private String safeErrorSummary;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (schemaVersion == null) schemaVersion = 1;
        if (status == null) status = "QUEUED";
        if (priority == null) priority = 50;
        if (attemptCount == null) attemptCount = 0;
        if (maxAttempts == null) maxAttempts = 3;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

