package com.hyrrapp.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "company_subscriptions", indexes = {
        @Index(name = "idx_subscription_company", columnList = "company_id"),
        @Index(name = "idx_subscription_status", columnList = "status"),
        @Index(name = "idx_subscription_period_end", columnList = "current_period_end"),
        @Index(name = "idx_subscription_provider", columnList = "billing_provider, provider_subscription_id")
})
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class CompanySubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "plan_code", nullable = false)
    private String planCode;

    @Builder.Default
    @Column(name = "plan_version", nullable = false)
    private Integer planVersion = 1;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(name = "current_period_start", nullable = false)
    private LocalDateTime currentPeriodStart;

    @Column(name = "current_period_end", nullable = false)
    private LocalDateTime currentPeriodEnd;

    @Column(name = "trial_start")
    private LocalDateTime trialStart;

    @Column(name = "trial_end")
    private LocalDateTime trialEnd;

    @Column(name = "cancel_requested_at")
    private LocalDateTime cancelRequestedAt;

    @Column(name = "cancel_effective_at")
    private LocalDateTime cancelEffectiveAt;

    @Column(name = "cancellation_reason")
    private String cancellationReason;

    @Builder.Default
    @Column(name = "billing_provider")
    private String billingProvider = "MOCK";

    @Column(name = "provider_customer_id")
    private String providerCustomerId;

    @Column(name = "provider_subscription_id")
    private String providerSubscriptionId;

    @Column(name = "provider_checkout_session_id")
    private String providerCheckoutSessionId;

    @Column(name = "provider_checkout_url", length = 1024)
    private String providerCheckoutUrl;

    @Builder.Default
    @Column(name = "auto_renew", nullable = false)
    private Boolean autoRenew = true;

    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (planVersion == null) {
            planVersion = 1;
        }
        if (autoRenew == null) {
            autoRenew = true;
        }
        if (billingProvider == null) {
            billingProvider = "MOCK";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public boolean isEntitled() {
        if (status == Status.ACTIVE || status == Status.TRIALING) {
            return currentPeriodEnd != null && currentPeriodEnd.isAfter(LocalDateTime.now());
        }
        if (status == Status.CANCEL_SCHEDULED) {
            // In cancel-at-period-end, company maintains full plan entitlement until period end
            return currentPeriodEnd != null && currentPeriodEnd.isAfter(LocalDateTime.now());
        }
        return false;
    }

    public enum Status {
        PENDING,
        TRIALING,
        ACTIVE,
        PAST_DUE,
        CANCEL_SCHEDULED,
        CANCELLED,
        EXPIRED,
        SUSPENDED
    }
}
