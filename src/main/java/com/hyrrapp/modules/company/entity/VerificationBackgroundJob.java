package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Enterprise durable background job entity for Company Verification (Module 26).
 * Supports atomic leasing, exponential retry with jitter, dead-lettering, and tenant isolation.
 */
@Entity
@Table(
        name = "verification_background_jobs",
        indexes = {
                @Index(name = "idx_verif_job_id", columnList = "job_id", unique = true),
                @Index(name = "idx_verif_job_status_sched", columnList = "status, scheduled_at"),
                @Index(name = "idx_verif_job_status_lease", columnList = "status, lease_expires_at"),
                @Index(name = "idx_verif_job_company", columnList = "company_id, created_at"),
                @Index(name = "idx_verif_job_type_status", columnList = "job_type, status"),
                @Index(name = "idx_verif_job_idemp", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationBackgroundJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true, length = 64)
    private String jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false, length = 50)
    private VerificationJobType jobType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private VerificationJobStatus status = VerificationJobStatus.QUEUED;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private int priority = 5;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(name = "reference_type", length = 64)
    private String referenceType;

    @Column(name = "payload_json", columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "idempotency_key", length = 255, unique = true)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "attempts", nullable = false)
    @Builder.Default
    private int attempts = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private int maxAttempts = 5;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "lease_token", length = 64)
    private String leaseToken;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "claimed_by", length = 100)
    private String claimedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", length = 50)
    private VerificationJobFailureCategory failureCategory;

    @Column(name = "failure_message", columnDefinition = "TEXT")
    private String failureMessage;

    @Column(name = "stack_trace", columnDefinition = "TEXT")
    private String stackTrace;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.scheduledAt == null) {
            this.scheduledAt = now;
        }
        if (this.status == null) {
            this.status = VerificationJobStatus.QUEUED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
