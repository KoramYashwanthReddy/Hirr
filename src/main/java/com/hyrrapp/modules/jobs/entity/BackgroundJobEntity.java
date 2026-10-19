package com.hyrrapp.modules.jobs.entity;

import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "background_jobs",
        indexes = {
                @Index(name = "idx_bg_jobs_status_next_attempt", columnList = "status, next_attempt_at"),
                @Index(name = "idx_bg_jobs_type_status", columnList = "job_type, status"),
                @Index(name = "idx_bg_jobs_tenant_status", columnList = "tenant_id, status"),
                @Index(name = "idx_bg_jobs_claim_lease", columnList = "status, claim_until"),
                @Index(name = "idx_bg_jobs_idempotency", columnList = "idempotency_key"),
                @Index(name = "idx_bg_jobs_agg", columnList = "aggregate_type, aggregate_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackgroundJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true, length = 128)
    private String jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 100)
    private JobType jobType;

    @Column(name = "job_name", length = 200)
    private String jobName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private JobStatus status = JobStatus.PENDING;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private Integer priority = 5;

    @Column(name = "aggregate_type", length = 100)
    private String aggregateType;

    @Column(name = "aggregate_id")
    private Long aggregateId;

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 5;

    @Column(name = "initial_delay_seconds", nullable = false)
    @Builder.Default
    private Integer initialDelaySeconds = 5;

    @Column(name = "max_delay_seconds", nullable = false)
    @Builder.Default
    private Integer maxDelaySeconds = 3600;

    @Column(name = "backoff_multiplier", nullable = false)
    @Builder.Default
    private Double backoffMultiplier = 2.0;

    @Column(name = "retry_jitter_seconds", nullable = false)
    @Builder.Default
    private Integer retryJitterSeconds = 3;

    @Column(name = "claim_token", length = 128)
    private String claimToken;

    @Column(name = "claim_until")
    private LocalDateTime claimUntil;

    @Column(name = "owner_worker_id", length = 128)
    private String ownerWorkerId;

    @Column(name = "execution_version", nullable = false)
    @Builder.Default
    private Long executionVersion = 1L;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "last_heartbeat_at")
    private LocalDateTime lastHeartbeatAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "error_category", length = 100)
    private ErrorCategory errorCategory;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "idempotency_key", length = 150)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "cron_expression", length = 100)
    private String cronExpression;

    @Column(name = "recurring", nullable = false)
    @Builder.Default
    private Boolean recurring = false;

    @Column(name = "paused", nullable = false)
    @Builder.Default
    private Boolean paused = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public int getAttemptCount() {
        return attemptCount != null ? attemptCount : 0;
    }

    public int getMaxAttempts() {
        return maxAttempts != null ? maxAttempts : 5;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.scheduledAt == null) {
            this.scheduledAt = LocalDateTime.now();
        }
        if (this.nextAttemptAt == null) {
            this.nextAttemptAt = this.scheduledAt;
        }
        if (this.status == null) {
            this.status = JobStatus.PENDING;
        }
        if (this.attemptCount == null) {
            this.attemptCount = 0;
        }
        if (this.executionVersion == null) {
            this.executionVersion = 1L;
        }
        if (this.priority == null) {
            this.priority = 5;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
