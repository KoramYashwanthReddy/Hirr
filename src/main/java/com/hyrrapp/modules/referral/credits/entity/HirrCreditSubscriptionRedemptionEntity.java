package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionOperationType;
import com.hyrrapp.modules.referral.credits.enums.SubscriptionRedemptionStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_subscription_redemptions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_sub_red_ref", columnNames = {"redemption_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_sub_red_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_sub_red_acct_status", columnList = "account_position_id, redemption_status, created_at"),
                @Index(name = "idx_hirr_cred_sub_red_user_status", columnList = "owner_user_id, redemption_status, created_at"),
                @Index(name = "idx_hirr_cred_sub_red_comp_status", columnList = "company_id, redemption_status, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditSubscriptionRedemptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "redemption_reference", nullable = false, length = 64)
    private String redemptionReference;

    @Column(name = "account_position_id", nullable = false)
    private Long accountPositionId;

    @Column(name = "wallet_reference", nullable = false, length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    private HirrCreditAccountType accountType;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_code", nullable = false, length = 100)
    private String planCode;

    @Column(name = "plan_name", nullable = false, length = 150)
    private String planName;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan_audience", nullable = false, length = 30)
    private PlanAudience planAudience;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 30)
    private BillingInterval billingInterval;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 32)
    @Builder.Default
    private SubscriptionRedemptionOperationType operationType = SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION;

    @Column(name = "existing_subscription_id")
    private Long existingSubscriptionId;

    @Column(name = "activated_subscription_id")
    private Long activatedSubscriptionId;

    @Column(name = "pricing_decision_reference", nullable = false, length = 64)
    private String pricingDecisionReference;

    @Column(name = "pricing_policy_code", nullable = false, length = 64)
    private String pricingPolicyCode;

    @Column(name = "pricing_policy_version", nullable = false)
    private Integer pricingPolicyVersion;

    @Column(name = "credits_required", nullable = false, precision = 16, scale = 2)
    private BigDecimal creditsRequired;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "consumption_tx_reference", length = 64)
    private String consumptionTxReference;

    @Column(name = "compensation_tx_reference", length = 64)
    private String compensationTxReference;

    @Column(name = "entitlements_provisioned_count", nullable = false)
    @Builder.Default
    private Integer entitlementsProvisionedCount = 0;

    @Column(name = "period_start")
    private LocalDateTime periodStart;

    @Column(name = "period_end")
    private LocalDateTime periodEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "redemption_status", nullable = false, length = 32)
    @Builder.Default
    private SubscriptionRedemptionStatus redemptionStatus = SubscriptionRedemptionStatus.REQUESTED;

    @Column(name = "failure_code", length = 64)
    private String failureCode;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 255)
    private String requestFingerprint;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "requested_by_user_id")
    private Long requestedByUserId;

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

    @PrePersist
    protected void onPrePersist() {
        if (this.operationType == null) {
            this.operationType = SubscriptionRedemptionOperationType.NEW_SUBSCRIPTION;
        }
        if (this.redemptionStatus == null) {
            this.redemptionStatus = SubscriptionRedemptionStatus.REQUESTED;
        }
        if (this.entitlementsProvisionedCount == null) {
            this.entitlementsProvisionedCount = 0;
        }
        if (this.retryCount == null) {
            this.retryCount = 0;
        }
    }
}

