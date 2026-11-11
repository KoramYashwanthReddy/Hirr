package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.PricingDecisionQuoteStatus;
import com.hyrrapp.modules.referral.credits.enums.PricingPolicyScope;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_pricing_decisions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_price_dec_ref", columnNames = {"decision_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_price_dec_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_price_dec_pol", columnList = "policy_code, policy_version"),
                @Index(name = "idx_hirr_cred_price_dec_owner", columnList = "account_type, owner_user_id, company_id, evaluated_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditPricingDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_reference", nullable = false, length = 64)
    private String decisionReference;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_reference", length = 64)
    private String policyReference;

    @Column(name = "policy_code", length = 64)
    private String policyCode;

    @Column(name = "policy_version")
    private Integer policyVersion;

    @Column(name = "valuation_policy_code", length = 64)
    private String valuationPolicyCode;

    @Column(name = "valuation_policy_version")
    private Integer valuationPolicyVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_resolved", nullable = false, length = 32)
    @Builder.Default
    private PricingPolicyScope scopeResolved = PricingPolicyScope.PLATFORM_DEFAULT;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    private HirrCreditAccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "feature_type", nullable = false, length = 64)
    private RedeemableFeatureType featureType;

    @Column(name = "feature_code", nullable = false, length = 64)
    private String featureCode;

    @Column(name = "applicable_plan_code", length = 64)
    private String applicablePlanCode;

    @Column(name = "quantity", nullable = false)
    @Builder.Default
    private Integer quantity = 1;

    @Column(name = "unit_credit_price", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal unitCreditPrice = BigDecimal.ZERO;

    @Column(name = "gross_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal grossCreditAmount = BigDecimal.ZERO;

    @Column(name = "discount_credit_amount", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal discountCreditAmount = BigDecimal.ZERO;

    @Column(name = "total_credit_requirement", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal totalCreditRequirement = BigDecimal.ZERO;

    @Column(name = "entitlement_quantity_granted", nullable = false)
    @Builder.Default
    private Integer entitlementQuantityGranted = 0;

    @Column(name = "entitlement_duration_days")
    private Integer entitlementDurationDays;

    @Column(name = "eligible", nullable = false)
    @Builder.Default
    private Boolean eligible = false;

    @Column(name = "eligibility_decision_code", nullable = false, length = 64)
    private String eligibilityDecisionCode;

    @Column(name = "rejection_reasons_json", columnDefinition = "TEXT")
    private String rejectionReasonsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "quote_status", nullable = false, length = 32)
    @Builder.Default
    private PricingDecisionQuoteStatus quoteStatus = PricingDecisionQuoteStatus.QUOTED;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "bound_reservation_reference", length = 64)
    private String boundReservationReference;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "evaluated_by_user_id")
    private Long evaluatedByUserId;

    @Column(name = "evaluated_at", nullable = false)
    private LocalDateTime evaluatedAt;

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
        if (this.evaluatedAt == null) {
            this.evaluatedAt = LocalDateTime.now();
        }
        if (this.quantity == null) {
            this.quantity = 1;
        }
        if (this.unitCreditPrice == null) {
            this.unitCreditPrice = BigDecimal.ZERO;
        }
        if (this.grossCreditAmount == null) {
            this.grossCreditAmount = BigDecimal.ZERO;
        }
        if (this.discountCreditAmount == null) {
            this.discountCreditAmount = BigDecimal.ZERO;
        }
        if (this.totalCreditRequirement == null) {
            this.totalCreditRequirement = BigDecimal.ZERO;
        }
        if (this.entitlementQuantityGranted == null) {
            this.entitlementQuantityGranted = 0;
        }
        if (this.eligible == null) {
            this.eligible = false;
        }
        if (this.quoteStatus == null) {
            this.quoteStatus = PricingDecisionQuoteStatus.QUOTED;
        }
        if (this.scopeResolved == null) {
            this.scopeResolved = PricingPolicyScope.PLATFORM_DEFAULT;
        }
    }
}

