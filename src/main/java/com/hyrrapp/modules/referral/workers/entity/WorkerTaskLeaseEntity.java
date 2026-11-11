package com.hyrrapp.modules.referral.workers.entity;

import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Durable PostgreSQL persistence for distributed background worker task leases,
 * mutual exclusion locks, attempt counters, and fencing tokens (Module 93).
 */
@Entity
@Table(
        name = "worker_task_leases",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_worker_task_lease_key", columnNames = {"task_key"})
        },
        indexes = {
                @Index(name = "idx_worker_task_lease_status_retry", columnList = "status, next_retry_at"),
                @Index(name = "idx_worker_task_lease_status_expiry", columnList = "status, lease_expires_at"),
                @Index(name = "idx_worker_task_lease_type_agg", columnList = "worker_type, aggregate_type, aggregate_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkerTaskLeaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_key", nullable = false, length = 128)
    private String taskKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "worker_type", nullable = false, length = 64)
    private WorkerType workerType;

    @Column(name = "aggregate_type", length = 64)
    private String aggregateType;

    @Column(name = "aggregate_id")
    private Long aggregateId;

    @Column(name = "tenant_id", length = 64)
    private String tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private WorkerTaskStatus status = WorkerTaskStatus.READY;

    @Column(name = "owner_instance_id", length = 128)
    private String ownerInstanceId;

    @Column(name = "claim_token", length = 64)
    private String claimToken;

    @Column(name = "fencing_token", nullable = false)
    @Builder.Default
    private Long fencingToken = 1L;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 5;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "last_error_category", length = 64)
    private String lastErrorCategory;

    @Column(name = "last_error_message", length = 1000)
    private String lastErrorMessage;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

