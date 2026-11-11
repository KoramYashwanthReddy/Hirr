package com.hyrrapp.modules.jobs.entity;

import com.hyrrapp.modules.jobs.enums.JobPromotionStatus;
import com.hyrrapp.modules.jobs.enums.JobPromotionTier;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Authoritative Job Promotion Entity (Module 18).
 * Tracks individual and company job promotion state, scheduling, duration, and metrics.
 */
@Entity
@Table(name = "job_promotions", indexes = {
        @Index(name = "idx_job_promotions_job_status", columnList = "job_id, status"),
        @Index(name = "idx_job_promotions_user_status", columnList = "user_id, status"),
        @Index(name = "idx_job_promotions_company_status", columnList = "company_id, status"),
        @Index(name = "idx_job_promotions_active_expires", columnList = "status, expires_at"),
        @Index(name = "idx_job_promotions_scheduled_start", columnList = "status, scheduled_start_at"),
        @Index(name = "idx_job_promotions_idempotency", columnList = "idempotency_key")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPromotion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "account_type", nullable = false, length = 30)
    @Builder.Default
    private String accountType = "INDIVIDUAL";

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "promotion_tier", nullable = false, length = 50)
    @Builder.Default
    private JobPromotionTier promotionTier = JobPromotionTier.FEATURED;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private JobPromotionStatus status = JobPromotionStatus.ACTIVE;

    @Column(name = "scheduled_start_at")
    private LocalDateTime scheduledStartAt;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by", length = 150)
    private String cancelledBy;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "impressions_count", nullable = false)
    @Builder.Default
    private Integer impressionsCount = 0;

    @Column(name = "clicks_count", nullable = false)
    @Builder.Default
    private Integer clicksCount = 0;

    @Column(name = "applications_count", nullable = false)
    @Builder.Default
    private Integer applicationsCount = 0;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "credit_redemption_reference", length = 64)
    private String creditRedemptionReference;

    @Column(name = "billing_mode", length = 48)
    @Builder.Default
    private String billingMode = "INCLUDED_SUBSCRIPTION_ENTITLEMENT";

    @Column(name = "credit_reservation_reference", length = 64)
    private String creditReservationReference;

    @Column(name = "credit_consumption_tx_ref", length = 64)
    private String creditConsumptionTxRef;

    @Column(name = "created_by", length = 150)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.impressionsCount == null) this.impressionsCount = 0;
        if (this.clicksCount == null) this.clicksCount = 0;
        if (this.applicationsCount == null) this.applicationsCount = 0;
        if (this.version == null) this.version = 0L;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isActive(LocalDateTime now) {
        if (this.status != JobPromotionStatus.ACTIVE) {
            return false;
        }
        if (this.expiresAt != null && this.expiresAt.isBefore(now)) {
            return false;
        }
        if (this.scheduledStartAt != null && this.scheduledStartAt.isAfter(now)) {
            return false;
        }
        return true;
    }
}
