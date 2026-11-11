package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.billing.entitlement.EntitlementSource;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.referral.credits.enums.AddonRedemptionStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_addon_redemptions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_addon_red_ref", columnNames = {"redemption_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_addon_red_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_addon_red_acct_status", columnList = "account_position_id, redemption_status, created_at"),
                @Index(name = "idx_hirr_cred_addon_red_user_status", columnList = "owner_user_id, redemption_status, created_at"),
                @Index(name = "idx_hirr_cred_addon_red_comp_status", columnList = "company_id, redemption_status, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditAddonRedemptionEntity {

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

    @Column(name = "related_subscription_id")
    private Long relatedSubscriptionId;

    @Column(name = "addon_id", nullable = false)
    private Long addonId;

    @Column(name = "addon_code", nullable = false, length = 100)
    private String addonCode;

    @Column(name = "addon_name", nullable = false, length = 150)
    private String addonName;

    @Enumerated(EnumType.STRING)
    @Column(name = "addon_audience", nullable = false, length = 30)
    private PlanAudience addonAudience;

    @Column(name = "feature_code", nullable = false, length = 100)
    private String featureCode;

    @Column(name = "requested_quantity", nullable = false)
    @Builder.Default
    private Integer requestedQuantity = 1;

    @Column(name = "granted_units", nullable = false)
    @Builder.Default
    private Integer grantedUnits = 1;

    @Column(name = "pricing_decision_reference", nullable = false, length = 64)
    private String pricingDecisionReference;

    @Column(name = "pricing_policy_code", nullable = false, length = 64)
    private String pricingPolicyCode;

    @Column(name = "pricing_policy_version", nullable = false)
    private Integer pricingPolicyVersion;

    @Column(name = "unit_credit_price", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unitCreditPrice = BigDecimal.ZERO;

    @Column(name = "discount_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal discountCredits = BigDecimal.ZERO;

    @Column(name = "credits_required", nullable = false, precision = 16, scale = 2)
    private BigDecimal creditsRequired;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "consumption_tx_reference", length = 64)
    private String consumptionTxReference;

    @Column(name = "compensation_tx_reference", length = 64)
    private String compensationTxReference;

    @Column(name = "addon_purchase_id")
    private Long addonPurchaseId;

    @Column(name = "activated_entitlement_id")
    private Long activatedEntitlementId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entitlement_source", length = 50)
    private EntitlementSource entitlementSource;

    @Column(name = "effective_from")
    private LocalDateTime effectiveFrom;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "redemption_status", nullable = false, length = 32)
    @Builder.Default
    private AddonRedemptionStatus redemptionStatus = AddonRedemptionStatus.REQUESTED;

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
        if (this.requestedQuantity == null || this.requestedQuantity < 1) {
            this.requestedQuantity = 1;
        }
        if (this.grantedUnits == null) {
            this.grantedUnits = 1;
        }
        if (this.unitCreditPrice == null) {
            this.unitCreditPrice = BigDecimal.ZERO;
        }
        if (this.discountCredits == null) {
            this.discountCredits = BigDecimal.ZERO;
        }
        if (this.redemptionStatus == null) {
            this.redemptionStatus = AddonRedemptionStatus.REQUESTED;
        }
        if (this.retryCount == null) {
            this.retryCount = 0;
        }
    }
}

