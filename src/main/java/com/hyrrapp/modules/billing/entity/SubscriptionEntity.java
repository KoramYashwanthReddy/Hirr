package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_subscriptions", indexes = {
        @Index(name = "idx_sub_company", columnList = "company_id"),
        @Index(name = "idx_sub_user", columnList = "user_id"),
        @Index(name = "idx_sub_status", columnList = "status"),
        @Index(name = "idx_sub_billing_account", columnList = "billing_account_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SubscriptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "subscriber_type", nullable = false, length = 30)
    private PlanAudience subscriberType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private SubscriptionStatus status = SubscriptionStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BillingInterval billingInterval;

    @Enumerated(EnumType.STRING)
    @Column(name = "interval_unit", length = 30)
    private com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit intervalUnit;

    @Column(name = "interval_count")
    @Builder.Default
    private Integer intervalCount = 1;

    @Column(name = "billing_anchor_day")
    private Integer billingAnchorDay;

    @Column(name = "current_period_start")
    private LocalDateTime currentPeriodStart;

    @Column(name = "current_period_end")
    private LocalDateTime currentPeriodEnd;

    @Column(name = "last_successful_renewal_date")
    private LocalDateTime lastSuccessfulRenewalDate;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal currentPrice;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "renewal_date")
    private LocalDateTime renewalDate;

    @Column(name = "trial_expiration_date")
    private LocalDateTime trialExpirationDate;

    @Column(name = "next_billing_date")
    private LocalDateTime nextBillingDate;

    @Column(name = "payment_status", length = 30)
    @Builder.Default
    private String paymentStatus = "PAID";

    @Column(name = "auto_renew")
    @Builder.Default
    private Boolean autoRenew = true;

    @Column(name = "canceled_at")
    private LocalDateTime canceledAt;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "cancellation_feedback", length = 1000)
    private String cancellationFeedback;

    @Column(name = "scheduled_cancellation_at")
    private LocalDateTime scheduledCancellationAt;

    @Column(name = "cancellation_effective_date")
    private LocalDateTime cancellationEffectiveDate;

    @Column(name = "grace_period_end_date")
    private LocalDateTime gracePeriodEndDate;

    @Column(name = "retry_count")
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "pending_plan_id")
    private Long pendingPlanId;

    @Column(name = "pending_plan_version_id")
    private Long pendingPlanVersionId;

    @Column(name = "pending_plan_change_operation_id")
    private Long pendingPlanChangeOperationId;

    @Column(name = "pending_plan_effective_date")
    private LocalDateTime pendingPlanEffectiveDate;

    @Column(name = "recurring_consent_status", length = 32)
    @Builder.Default
    private String recurringConsentStatus = "AUTHORIZED";

    @Column(name = "recurring_mandate_id", length = 128)
    private String recurringMandateId;

    @Column(name = "stored_payment_method_id", length = 128)
    private String storedPaymentMethodId;

    @Column(name = "provider_subscription_id", length = 128)
    private String providerSubscriptionId;

    @Column(name = "last_credit_redemption_reference", length = 64)
    private String lastCreditRedemptionReference;

    @Column(name = "redeemed_with_credits", nullable = false)
    @Builder.Default
    private Boolean redeemedWithCredits = false;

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

    public com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit getEffectiveIntervalUnit() {
        if (intervalUnit != null) return intervalUnit;
        return billingInterval != null && billingInterval.getUnit() != null ? billingInterval.getUnit() : com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit.MONTH;
    }

    public int getEffectiveIntervalCount() {
        if (intervalCount != null && intervalCount > 0) return intervalCount;
        return billingInterval != null && billingInterval.getCount() > 0 ? billingInterval.getCount() : 1;
    }

    public int getEffectiveAnchorDay() {
        if (billingAnchorDay != null && billingAnchorDay >= 1 && billingAnchorDay <= 31) {
            return billingAnchorDay;
        }
        if (startDate != null) {
            return startDate.getDayOfMonth();
        }
        return 1;
    }

    public LocalDateTime getEffectiveCurrentPeriodStart() {
        if (currentPeriodStart != null) return currentPeriodStart;
        return startDate != null ? startDate : createdAt;
    }

    public LocalDateTime getEffectiveCurrentPeriodEnd() {
        if (currentPeriodEnd != null) return currentPeriodEnd;
        if (renewalDate != null) return renewalDate;
        return nextBillingDate;
    }
}
