package com.hyrrapp.modules.billing.exception.entity;

import com.hyrrapp.modules.billing.exception.domain.ExceptionRiskLevel;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "subscription_exceptions", indexes = {
        @Index(name = "idx_sub_exception_num", columnList = "exception_number", unique = true),
        @Index(name = "idx_sub_exception_company", columnList = "company_id"),
        @Index(name = "idx_sub_exception_sub", columnList = "subscription_id"),
        @Index(name = "idx_sub_exception_status", columnList = "status"),
        @Index(name = "idx_sub_exception_type", columnList = "exception_type"),
        @Index(name = "idx_sub_exception_dates", columnList = "effective_from, effective_to")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionExceptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "exception_number", nullable = false, unique = true, length = 100)
    private String exceptionNumber;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "contract_id")
    private Long contractId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SubscriptionExceptionCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "exception_type", nullable = false, length = 50)
    private SubscriptionExceptionType exceptionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private SubscriptionExceptionStatus status = SubscriptionExceptionStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 30)
    @Builder.Default
    private ExceptionRiskLevel riskLevel = ExceptionRiskLevel.MEDIUM;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 2000)
    private String justification;

    @Column(name = "internal_notes", columnDefinition = "TEXT")
    private String internalNotes;

    // Scoped resource targets
    @Column(name = "target_feature_code", length = 100)
    private String targetFeatureCode;

    @Column(name = "target_metric_key", length = 100)
    private String targetMetricKey;

    @Column(name = "original_seat_limit")
    private Integer originalSeatLimit;

    @Column(name = "requested_seat_limit")
    private Integer requestedSeatLimit;

    @Column(name = "original_quota_limit", precision = 18, scale = 4)
    private BigDecimal originalQuotaLimit;

    @Column(name = "requested_quota_limit", precision = 18, scale = 4)
    private BigDecimal requestedQuotaLimit;

    @Column(name = "original_date_value")
    private LocalDateTime originalDateValue;

    @Column(name = "requested_date_value")
    private LocalDateTime requestedDateValue;

    @Column(name = "custom_value_json", columnDefinition = "TEXT")
    private String customValueJson;

    // Effective date interval
    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    // Requester audit
    @Column(name = "requester_user_id")
    private Long requesterUserId;

    @Column(name = "requester_email", length = 150)
    private String requesterEmail;

    // Reviewer assignment
    @Column(name = "assigned_reviewer_user_id")
    private Long assignedReviewerUserId;

    @Column(name = "assigned_reviewer_email", length = 150)
    private String assignedReviewerEmail;

    // Approval details
    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

    @Column(name = "approved_by_email", length = 150)
    private String approvedByEmail;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "expired_at")
    private LocalDateTime expiredAt;

    // Revocation details
    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by_user_id")
    private Long revokedByUserId;

    @Column(name = "revoked_by_email", length = 150)
    private String revokedByEmail;

    @Column(name = "revocation_reason", length = 1000)
    private String revocationReason;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.effectiveFrom == null) {
            this.effectiveFrom = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public boolean isCurrentlyEffectiveAt(LocalDateTime evalTime) {
        if (this.status != SubscriptionExceptionStatus.ACTIVE) {
            return false;
        }
        if (this.effectiveFrom != null && evalTime.isBefore(this.effectiveFrom)) {
            return false;
        }
        if (this.effectiveTo != null && evalTime.isAfter(this.effectiveTo)) {
            return false;
        }
        return true;
    }
}
