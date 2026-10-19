package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_tax_calculation_records",
        indexes = {
                @Index(name = "idx_tax_calc_ref", columnList = "calculation_reference"),
                @Index(name = "idx_tax_calc_ctx", columnList = "context_type, context_reference_id"),
                @Index(name = "idx_tax_calc_account", columnList = "billing_account_id, calculated_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxCalculationRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "calculation_reference", nullable = false, unique = true, length = 100)
    private String calculationReference;

    @Column(name = "context_type", nullable = false, length = 50)
    private String contextType; // CHECKOUT_QUOTE, INVOICE_FINALIZATION, SIMULATION, MANUAL_QUOTE

    @Column(name = "context_reference_id", length = 150)
    private String contextReferenceId; // invoiceNumber, checkoutSessionId, etc.

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "jurisdiction_code", nullable = false, length = 50)
    private String jurisdictionCode;

    @Column(name = "category_code", nullable = false, length = 50)
    private String categoryCode;

    @Column(name = "rule_identifier", length = 100)
    private String ruleIdentifier;

    @Column(name = "rule_version")
    private Integer ruleVersion;

    @Column(name = "pricing_mode", nullable = false, length = 30)
    private String pricingMode;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "gross_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal grossAmount;

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "taxable_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxableAmount;

    @Column(name = "effective_tax_rate", nullable = false, precision = 7, scale = 4)
    private BigDecimal effectiveTaxRate;

    @Column(name = "total_tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalTaxAmount;

    @Column(name = "final_total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal finalTotalAmount;

    @Column(name = "is_reverse_charge", nullable = false)
    @Builder.Default
    private Boolean isReverseCharge = false;

    @Column(name = "is_exempt", nullable = false)
    @Builder.Default
    private Boolean isExempt = false;

    @Column(name = "components_breakdown_json", columnDefinition = "TEXT")
    private String componentsBreakdownJson;

    @Column(name = "calculation_provenance_notes", length = 1000)
    private String calculationProvenanceNotes;

    @CreationTimestamp
    @Column(name = "calculated_at", nullable = false, updatable = false)
    private LocalDateTime calculatedAt;
}
