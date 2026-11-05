package com.hyrrapp.notification.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Module 24: ScheduledJob JPA Entity representing a durable background job,
 * reminder, or scheduled recovery task with lease-based claiming and fencing tokens.
 */
@Entity
@Table(
        name = "scheduled_jobs",
        indexes = {
                @Index(name = "idx_sched_jobs_claim", columnList = "status, scheduled_time"),
                @Index(name = "idx_sched_jobs_retry_claim", columnList = "status, next_attempt_time"),
                @Index(name = "idx_sched_jobs_lease_stale", columnList = "status, lease_expires_at"),
                @Index(name = "idx_sched_jobs_tenant_recip", columnList = "tenant_id, recipient_id, created_at"),
                @Index(name = "idx_sched_jobs_type", columnList = "job_type, status"),
                @Index(name = "idx_sched_jobs_biz_entity", columnList = "business_entity_type, business_entity_id"),
                @Index(name = "uk_sched_jobs_idempotency", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduledJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_key", nullable = false, unique = true, length = 64)
    private String jobKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 64)
    private ScheduledJobType jobType;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    @Column(name = "recipient_email", length = 255)
    private String recipientEmail;

    @Column(name = "business_entity_id", length = 128)
    private String businessEntityId;

    @Column(name = "business_entity_type", length = 64)
    private String businessEntityType;

    @Column(name = "scheduled_time", nullable = false)
    private LocalDateTime scheduledTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ScheduledJobStatus status = ScheduledJobStatus.SCHEDULED;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private int maxAttempts = 3;

    @Column(name = "next_attempt_time")
    private LocalDateTime nextAttemptTime;

    @Column(name = "lease_owner", length = 128)
    private String leaseOwner;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "fencing_token", nullable = false)
    @Builder.Default
    private Long fencingToken = 0L;

    @Column(name = "idempotency_key", unique = true, length = 150)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "payload", length = 2048)
    private String payload;

    @Column(name = "last_error", length = 1000)
    private String lastError;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_error_category", length = 64)
    private FailureClassification lastErrorCategory;

    @Column(name = "escalated", nullable = false)
    @Builder.Default
    private boolean escalated = false;

    @Column(name = "escalation_level", nullable = false)
    @Builder.Default
    private int escalationLevel = 0;

    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by", length = 128)
    private String cancelledBy;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (status == null) status = ScheduledJobStatus.SCHEDULED;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

