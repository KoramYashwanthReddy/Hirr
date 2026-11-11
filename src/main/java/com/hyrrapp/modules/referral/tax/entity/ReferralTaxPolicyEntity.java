package com.hyrrapp.modules.referral.tax.entity;

import com.hyrrapp.modules.referral.tax.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_tax_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_tax_pol_code_comp", columnNames = {"company_id", "policy_code"})
        },
        indexes = {
                @Index(name = "idx_ref_tax_pol_comp", columnList = "company_id"),
                @Index(name = "idx_ref_tax_pol_status", columnList = "status"),
                @Index(name = "idx_ref_tax_pol_jurisdiction", columnList = "jurisdiction"),
                @Index(name = "idx_ref_tax_pol_effective", columnList = "effective_from, effective_until")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralTaxPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 255)
    private String policyName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "jurisdiction", nullable = false, length = 64)
    private String jurisdiction;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_category", nullable = false, length = 32)
    @Builder.Default
    private RecipientTaxCategory recipientCategory = RecipientTaxCategory.ANY;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_category", nullable = false, length = 32)
    @Builder.Default
    private RewardTaxCategory rewardCategory = RewardTaxCategory.ANY;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private TaxPolicyStatus status = TaxPolicyStatus.DRAFT;

    @Column(name = "current_version", nullable = false)
    @Builder.Default
    private Integer currentVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, length = 32)
    @Builder.Default
    private WithholdingCalculationMethod calculationMethod = WithholdingCalculationMethod.PERCENTAGE;

    @Column(name = "rate_percentage", precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal ratePercentage = BigDecimal.ZERO;

    @Column(name = "flat_amount", precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal flatAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "withholding_base_type", nullable = false, length = 32)
    @Builder.Default
    private WithholdingBaseType withholdingBaseType = WithholdingBaseType.GROSS_BOUNTY;

    @Column(name = "threshold_amount", precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal thresholdAmount = BigDecimal.ZERO;

    @Column(name = "min_withholding_amount", precision = 18, scale = 4)
    private BigDecimal minWithholdingAmount;

    @Column(name = "max_withholding_amount", precision = 18, scale = 4)
    private BigDecimal maxWithholdingAmount;

    @Column(name = "requires_tax_documentation", nullable = false)
    @Builder.Default
    private Boolean requiresTaxDocumentation = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_documentation_type", nullable = false, length = 32)
    @Builder.Default
    private TaxDocumentationType requiredDocumentationType = TaxDocumentationType.NONE;

    @Column(name = "currency", nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "published_by_user_id")
    private Long publishedByUserId;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (status == null) status = TaxPolicyStatus.DRAFT;
        if (currentVersion == null) currentVersion = 1;
        if (recipientCategory == null) recipientCategory = RecipientTaxCategory.ANY;
        if (rewardCategory == null) rewardCategory = RewardTaxCategory.ANY;
        if (calculationMethod == null) calculationMethod = WithholdingCalculationMethod.PERCENTAGE;
        if (withholdingBaseType == null) withholdingBaseType = WithholdingBaseType.GROSS_BOUNTY;
        if (requiresTaxDocumentation == null) requiresTaxDocumentation = false;
        if (requiredDocumentationType == null) requiredDocumentationType = TaxDocumentationType.NONE;
        if (currency == null) currency = "USD";
        if (ratePercentage == null) ratePercentage = BigDecimal.ZERO;
        if (flatAmount == null) flatAmount = BigDecimal.ZERO;
        if (thresholdAmount == null) thresholdAmount = BigDecimal.ZERO;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
