package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Persistent audit and coordination entity for Recruitment Feature, Featured Job Listing,
 * and Job Campaign Credit Redemptions (Module 69).
 */
@Entity
@Table(name = "hirr_credit_recruitment_feature_redemptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditRecruitmentFeatureRedemptionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "redemption_reference", nullable = false, unique = true, length = 64)
    private String redemptionReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 64)
    private RecruitmentCreditFeatureOperationType operationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_type", nullable = false, length = 64)
    private RedeemableFeatureType featureType;

    @Column(name = "feature_code", nullable = false, length = 100)
    private String featureCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_mode", nullable = false, length = 48)
    private RecruitmentFeatureBillingMode billingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "redemption_status", nullable = false, length = 40)
    @Builder.Default
    private RecruitmentFeatureRedemptionStatus redemptionStatus = RecruitmentFeatureRedemptionStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "activation_status", nullable = false, length = 40)
    @Builder.Default
    private RecruitmentFeatureActivationStatus activationStatus = RecruitmentFeatureActivationStatus.PENDING;

    @Column(name = "account_position_id")
    private Long accountPositionId;

    @Column(name = "wallet_reference", length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    private HirrCreditAccountType accountType;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "target_job_id")
    private Long targetJobId;

    @Column(name = "target_campaign_id")
    private Long targetCampaignId;

    @Column(name = "target_campaign_job_id")
    private Long targetCampaignJobId;

    @Column(name = "promotion_id")
    private Long promotionId;

    @Column(name = "promotion_tier", length = 50)
    private String promotionTier;

    @Column(name = "addon_purchase_id")
    private Long addonPurchaseId;

    @Column(name = "subscription_plan_code", length = 100)
    private String subscriptionPlanCode;

    @Column(name = "requested_quantity", nullable = false)
    @Builder.Default
    private Integer requestedQuantity = 1;

    @Column(name = "granted_duration_days", nullable = false)
    @Builder.Default
    private Integer grantedDurationDays = 14;

    @Column(name = "priority_boost_delta", nullable = false)
    @Builder.Default
    private Integer priorityBoostDelta = 0;

    @Column(name = "extension_applied", nullable = false)
    @Builder.Default
    private Boolean extensionApplied = false;

    @Column(name = "previous_expires_at")
    private LocalDateTime previousExpiresAt;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "pricing_decision_reference", length = 64)
    private String pricingDecisionReference;

    @Column(name = "pricing_policy_code", length = 64)
    private String pricingPolicyCode;

    @Column(name = "pricing_policy_version")
    private Integer pricingPolicyVersion;

    @Column(name = "unit_credit_price", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unitCreditPrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "discount_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal discountCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "credits_required", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditsRequired = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "credits_reserved", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditsReserved = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "credits_consumed", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal creditsConsumed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "consumption_ledger_tx_id")
    private Long consumptionLedgerTxId;

    @Column(name = "consumption_ledger_tx_ref", length = 64)
    private String consumptionLedgerTxRef;

    @Column(name = "reversal_ledger_tx_id")
    private Long reversalLedgerTxId;

    @Column(name = "reversal_ledger_tx_ref", length = 64)
    private String reversalLedgerTxRef;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 255)
    private String requestFingerprint;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "failure_code", length = 64)
    private String failureCode;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "reconciliation_required", nullable = false)
    @Builder.Default
    private Boolean reconciliationRequired = false;

    @Column(name = "reconciliation_notes", columnDefinition = "TEXT")
    private String reconciliationNotes;

    @Column(name = "initiated_by_user_id", nullable = false)
    private Long initiatedByUserId;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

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
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.version == null) {
            this.version = 0L;
        }
        if (this.requestedQuantity == null || this.requestedQuantity <= 0) {
            this.requestedQuantity = 1;
        }
        if (this.grantedDurationDays == null) {
            this.grantedDurationDays = 14;
        }
        if (this.priorityBoostDelta == null) {
            this.priorityBoostDelta = 0;
        }
        if (this.extensionApplied == null) {
            this.extensionApplied = false;
        }
        if (this.retryCount == null) {
            this.retryCount = 0;
        }
        if (this.reconciliationRequired == null) {
            this.reconciliationRequired = false;
        }
        if (this.unitCreditPrice == null) {
            this.unitCreditPrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (this.discountCredits == null) {
            this.discountCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (this.creditsRequired == null) {
            this.creditsRequired = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (this.creditsReserved == null) {
            this.creditsReserved = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (this.creditsConsumed == null) {
            this.creditsConsumed = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

