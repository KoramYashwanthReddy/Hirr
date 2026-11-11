package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_redemption_pricing_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_price_pol_ref", columnNames = {"pricing_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_price_pol_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_hirr_cred_price_pol_ver", columnNames = {"policy_code", "policy_version"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_price_feat_status", columnList = "feature_type, feature_code, status"),
                @Index(name = "idx_hirr_cred_price_acct_status", columnList = "allowed_account_type, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditRedemptionPricingPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pricing_reference", nullable = false, length = 64)
    private String pricingReference;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "valuation_policy_code", length = 64)
    @Builder.Default
    private String valuationPolicyCode = "INTERNAL_PLATFORM_CREDIT_STANDARD";

    @Column(name = "priority_precedence", nullable = false)
    @Builder.Default
    private Integer priorityPrecedence = 100;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_type", nullable = false, length = 64)
    private RedeemableFeatureType featureType;

    @Column(name = "feature_code", nullable = false, length = 64)
    private String featureCode;

    @Column(name = "feature_name", nullable = false, length = 255)
    private String featureName;

    @Enumerated(EnumType.STRING)
    @Column(name = "allowed_account_type", nullable = false, length = 48)
    @Builder.Default
    private HirrCreditAccountType allowedAccountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Column(name = "applicable_plan_code", length = 64)
    private String applicablePlanCode;

    @Column(name = "credits_required", nullable = false, precision = 16, scale = 2)
    private BigDecimal creditsRequired;

    @Column(name = "min_quantity", nullable = false)
    @Builder.Default
    private Integer minQuantity = 1;

    @Column(name = "max_quantity", nullable = false)
    @Builder.Default
    private Integer maxQuantity = 100;

    @Column(name = "promotional_discount_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal promotionalDiscountPercentage = BigDecimal.ZERO;

    @Column(name = "promotional_discount_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal promotionalDiscountCredits = BigDecimal.ZERO;

    @Column(name = "allow_zero_credit_promotional", nullable = false)
    @Builder.Default
    private Boolean allowZeroCreditPromotional = false;

    @Column(name = "platform_wide_restriction", nullable = false)
    @Builder.Default
    private Boolean platformWideRestriction = false;

    @Column(name = "redemption_blocked", nullable = false)
    @Builder.Default
    private Boolean redemptionBlocked = false;

    @Column(name = "allow_company_override", nullable = false)
    @Builder.Default
    private Boolean allowCompanyOverride = true;

    @Column(name = "entitlement_quantity", nullable = false)
    @Builder.Default
    private Integer entitlementQuantity = 1;

    @Column(name = "entitlement_duration_days")
    private Integer entitlementDurationDays;

    @Column(name = "max_redemptions_per_period")
    private Integer maxRedemptionsPerPeriod;

    @Column(name = "requires_reservation", nullable = false)
    @Builder.Default
    private Boolean requiresReservation = true;

    @Column(name = "reservation_ttl_minutes", nullable = false)
    @Builder.Default
    private Integer reservationTtlMinutes = 30;

    @Column(name = "honor_reserved_price_version", nullable = false)
    @Builder.Default
    private Boolean honorReservedPriceVersion = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CreditPolicyStatus status = CreditPolicyStatus.DRAFT;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "activation_conditions_json", columnDefinition = "TEXT")
    private String activationConditionsJson;

    @Column(name = "rollback_from_version")
    private Integer rollbackFromVersion;

    @Column(name = "superseded_by_version")
    private Integer supersededByVersion;

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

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
        if (this.effectiveFrom == null) {
            this.effectiveFrom = LocalDateTime.now();
        }
        if (this.policyVersion == null) {
            this.policyVersion = 1;
        }
        if (this.valuationPolicyCode == null || this.valuationPolicyCode.isBlank()) {
            this.valuationPolicyCode = "INTERNAL_PLATFORM_CREDIT_STANDARD";
        }
        if (this.priorityPrecedence == null) {
            this.priorityPrecedence = this.companyId != null ? 200 : 100;
        }
        if (this.minQuantity == null) {
            this.minQuantity = 1;
        }
        if (this.maxQuantity == null) {
            this.maxQuantity = 100;
        }
        if (this.promotionalDiscountPercentage == null) {
            this.promotionalDiscountPercentage = BigDecimal.ZERO;
        }
        if (this.promotionalDiscountCredits == null) {
            this.promotionalDiscountCredits = BigDecimal.ZERO;
        }
        if (this.allowZeroCreditPromotional == null) {
            this.allowZeroCreditPromotional = false;
        }
        if (this.platformWideRestriction == null) {
            this.platformWideRestriction = false;
        }
        if (this.redemptionBlocked == null) {
            this.redemptionBlocked = false;
        }
        if (this.allowCompanyOverride == null) {
            this.allowCompanyOverride = true;
        }
        if (this.entitlementQuantity == null) {
            this.entitlementQuantity = 1;
        }
        if (this.requiresReservation == null) {
            this.requiresReservation = true;
        }
        if (this.reservationTtlMinutes == null) {
            this.reservationTtlMinutes = 30;
        }
        if (this.honorReservedPriceVersion == null) {
            this.honorReservedPriceVersion = true;
        }
        if (this.status == null) {
            this.status = CreditPolicyStatus.DRAFT;
        }
    }
}

