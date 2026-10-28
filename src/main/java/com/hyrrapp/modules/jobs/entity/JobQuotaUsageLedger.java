package com.hyrrapp.modules.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Immutable audit ledger of job posting quota consumption and active slot lifecycle events (Module 17).
 * Provides auditable records for tracking credits consumed, slots reserved, releases, and reconciliation.
 */
@Entity
@Table(
        name = "job_quota_usage_ledger",
        indexes = {
                @Index(name = "idx_job_quota_ledger_user_period", columnList = "user_id, billing_period_start"),
                @Index(name = "idx_job_quota_ledger_company_period", columnList = "company_id, billing_period_start"),
                @Index(name = "idx_job_quota_ledger_job_id", columnList = "job_id"),
                @Index(name = "idx_job_quota_ledger_idempotency", columnList = "idempotency_key"),
                @Index(name = "idx_job_quota_ledger_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobQuotaUsageLedger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "account_type", nullable = false, length = 30)
    @Builder.Default
    private String accountType = "INDIVIDUAL";

    @Column(name = "plan_tier", nullable = false, length = 50)
    @Builder.Default
    private String planTier = "FREE";

    @Column(name = "operation_type", nullable = false, length = 50)
    private String operationType;

    @Column(name = "credit_delta", nullable = false)
    @Builder.Default
    private Integer creditDelta = 0;

    @Column(name = "posts_consumed_after", nullable = false)
    @Builder.Default
    private Integer postsConsumedAfter = 0;

    @Column(name = "active_jobs_after", nullable = false)
    @Builder.Default
    private Integer activeJobsAfter = 0;

    @Column(name = "billing_period_start")
    private LocalDateTime billingPeriodStart;

    @Column(name = "billing_period_end")
    private LocalDateTime billingPeriodEnd;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "actor_username", length = 150)
    private String actorUsername;

    @Column(name = "workflow", length = 100)
    private String workflow;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
