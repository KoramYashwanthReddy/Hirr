package com.hyrrapp.modules.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persisted quota ledger and active posting limits for individual and company job posters (Module 03).
 * Represents:
 * - Free: 1 lifetime post, max 1 active
 * - Premium: 5 new posts/mo, max 3 active
 * - Pro: 10 new posts/mo, max 7 active
 * Features configurable listing duration (default 30 days) and optimistic locking.
 */
@Entity
@Table(
        name = "job_posting_quotas",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_job_posting_quotas_user_period", columnNames = {"user_id", "billing_period_start"})
        },
        indexes = {
                @Index(name = "idx_job_posting_quotas_user", columnList = "user_id"),
                @Index(name = "idx_job_posting_quotas_company", columnList = "company_id"),
                @Index(name = "idx_job_posting_quotas_period", columnList = "billing_period_start, billing_period_end")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobPostingQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "account_type", nullable = false, length = 30)
    @Builder.Default
    private String accountType = "INDIVIDUAL";

    @Column(name = "plan_tier", nullable = false, length = 50)
    @Builder.Default
    private String planTier = "FREE";

    @Column(name = "billing_period_start")
    private LocalDateTime billingPeriodStart;

    @Column(name = "billing_period_end")
    private LocalDateTime billingPeriodEnd;

    @Column(name = "total_posts_allocated", nullable = false)
    @Builder.Default
    private Integer totalPostsAllocated = 1;

    @Column(name = "posts_consumed", nullable = false)
    @Builder.Default
    private Integer postsConsumed = 0;

    @Column(name = "max_active_jobs", nullable = false)
    @Builder.Default
    private Integer maxActiveJobs = 1;

    @Column(name = "active_jobs_count", nullable = false)
    @Builder.Default
    private Integer activeJobsCount = 0;

    @Column(name = "listing_duration_days", nullable = false)
    @Builder.Default
    private Integer listingDurationDays = 30;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean canPostNewJob() {
        return hasAvailablePostingCredit() && hasAvailableActiveJobCapacity();
    }

    public boolean hasAvailablePostingCredit() {
        return postsConsumed < totalPostsAllocated;
    }

    public boolean hasAvailableActiveJobCapacity() {
        return activeJobsCount < maxActiveJobs;
    }

    public int getRemainingPostingCredits() {
        return Math.max(0, totalPostsAllocated - postsConsumed);
    }

    public int getRemainingActiveJobCapacity() {
        return Math.max(0, maxActiveJobs - activeJobsCount);
    }

    public void consumePostCredit() {
        this.postsConsumed++;
        this.activeJobsCount++;
    }

    public void consumePostingCreditOnly() {
        this.postsConsumed++;
    }

    public void reserveActiveSlotOnly() {
        this.activeJobsCount++;
    }

    public void releaseActiveSlot() {
        if (this.activeJobsCount > 0) {
            this.activeJobsCount--;
        }
    }
}
