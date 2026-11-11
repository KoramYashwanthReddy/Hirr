package com.hyrrapp.modules.referral.tax.entity;

import com.hyrrapp.modules.referral.tax.enums.*;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_tax_policy_versions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_tax_pol_ver", columnNames = {"policy_id", "version_number"})
        },
        indexes = {
                @Index(name = "idx_ref_tax_pol_ver_pol", columnList = "policy_id"),
                @Index(name = "idx_ref_tax_pol_ver_comp", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralTaxPolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_name", nullable = false, length = 255)
    private String policyName;

    @Column(name = "jurisdiction", nullable = false, length = 64)
    private String jurisdiction;

    @Enumerated(EnumType.STRING)
    @Column(name = "recipient_category", nullable = false, length = 32)
    private RecipientTaxCategory recipientCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_category", nullable = false, length = 32)
    private RewardTaxCategory rewardCategory;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_until")
    private LocalDateTime effectiveUntil;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, length = 32)
    private WithholdingCalculationMethod calculationMethod;

    @Column(name = "rate_percentage", precision = 7, scale = 4)
    private BigDecimal ratePercentage;

    @Column(name = "flat_amount", precision = 18, scale = 4)
    private BigDecimal flatAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "withholding_base_type", nullable = false, length = 32)
    private WithholdingBaseType withholdingBaseType;

    @Column(name = "threshold_amount", precision = 18, scale = 4)
    private BigDecimal thresholdAmount;

    @Column(name = "min_withholding_amount", precision = 18, scale = 4)
    private BigDecimal minWithholdingAmount;

    @Column(name = "max_withholding_amount", precision = 18, scale = 4)
    private BigDecimal maxWithholdingAmount;

    @Column(name = "requires_tax_documentation", nullable = false)
    private Boolean requiresTaxDocumentation;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_documentation_type", nullable = false, length = 32)
    private TaxDocumentationType requiredDocumentationType;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "change_reason", columnDefinition = "TEXT")
    private String changeReason;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
