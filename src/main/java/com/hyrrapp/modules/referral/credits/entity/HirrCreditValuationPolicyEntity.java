package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_valuation_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_val_pol_ref", columnNames = {"valuation_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_val_pol_idem", columnNames = {"idempotency_key"}),
                @UniqueConstraint(name = "uk_hirr_cred_val_pol_ver", columnNames = {"valuation_code", "valuation_version"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditValuationPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "valuation_reference", nullable = false, length = 64)
    private String valuationReference;

    @Column(name = "valuation_code", nullable = false, length = 64)
    private String valuationCode;

    @Column(name = "valuation_version", nullable = false)
    @Builder.Default
    private Integer valuationVersion = 1;

    @Column(name = "valuation_name", nullable = false, length = 255)
    private String valuationName;

    @Column(name = "credit_denomination", nullable = false, length = 32)
    @Builder.Default
    private String creditDenomination = "HIRR_CREDITS";

    @Column(name = "decimal_scale", nullable = false)
    @Builder.Default
    private Integer decimalScale = 2;

    @Column(name = "monetary_equivalence_forbidden", nullable = false)
    @Builder.Default
    private Boolean monetaryEquivalenceForbidden = true;

    @Column(name = "cash_withdrawal_forbidden", nullable = false)
    @Builder.Default
    private Boolean cashWithdrawalForbidden = true;

    @Column(name = "default_reservation_ttl_minutes", nullable = false)
    @Builder.Default
    private Integer defaultReservationTtlMinutes = 30;

    @Column(name = "honor_reserved_quote_on_price_change", nullable = false)
    @Builder.Default
    private Boolean honorReservedQuoteOnPriceChange = true;

    @Column(name = "allow_company_pricing_overrides", nullable = false)
    @Builder.Default
    private Boolean allowCompanyPricingOverrides = true;

    @Column(name = "max_single_redemption_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal maxSingleRedemptionCredits = new BigDecimal("100000.00");

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CreditPolicyStatus status = CreditPolicyStatus.DRAFT;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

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
        if (this.valuationVersion == null) {
            this.valuationVersion = 1;
        }
        if (this.creditDenomination == null || this.creditDenomination.isBlank()) {
            this.creditDenomination = "HIRR_CREDITS";
        }
        if (this.decimalScale == null) {
            this.decimalScale = 2;
        }
        if (this.monetaryEquivalenceForbidden == null) {
            this.monetaryEquivalenceForbidden = true;
        }
        if (this.cashWithdrawalForbidden == null) {
            this.cashWithdrawalForbidden = true;
        }
        if (this.defaultReservationTtlMinutes == null) {
            this.defaultReservationTtlMinutes = 30;
        }
        if (this.honorReservedQuoteOnPriceChange == null) {
            this.honorReservedQuoteOnPriceChange = true;
        }
        if (this.allowCompanyPricingOverrides == null) {
            this.allowCompanyPricingOverrides = true;
        }
        if (this.maxSingleRedemptionCredits == null) {
            this.maxSingleRedemptionCredits = new BigDecimal("100000.00");
        }
        if (this.status == null) {
            this.status = CreditPolicyStatus.DRAFT;
        }
    }
}

