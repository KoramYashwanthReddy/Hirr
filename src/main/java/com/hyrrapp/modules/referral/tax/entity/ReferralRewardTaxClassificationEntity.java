package com.hyrrapp.modules.referral.tax.entity;

import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import com.hyrrapp.modules.referral.tax.enums.WithholdingBaseType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_reward_tax_classifications",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_tax_cls_ref", columnNames = {"classification_reference"}),
                @UniqueConstraint(name = "uk_ref_tax_cls_reward_ob", columnNames = {"reward_obligation_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_tax_cls_comp", columnList = "company_id"),
                @Index(name = "idx_ref_tax_cls_recip", columnList = "recipient_user_id"),
                @Index(name = "idx_ref_tax_cls_status", columnList = "classification_status"),
                @Index(name = "idx_ref_tax_cls_policy", columnList = "policy_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRewardTaxClassificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "classification_reference", nullable = false, length = 64)
    private String classificationReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "referral_id")
    private Long referralId;

    @Column(name = "application_id")
    private Long applicationId;

    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    @Column(name = "reward_obligation_reference", nullable = false, length = 64)
    private String rewardObligationReference;

    @Column(name = "policy_id")
    private Long policyId;

    @Column(name = "policy_version_id")
    private Long policyVersionId;

    @Column(name = "policy_code", length = 64)
    private String policyCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification_status", nullable = false, length = 32)
    @Builder.Default
    private TaxClassificationStatus classificationStatus = TaxClassificationStatus.CLASSIFICATION_PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "withholding_base_type", length = 32)
    private WithholdingBaseType withholdingBaseType;

    @Column(name = "gross_reward_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal grossRewardAmount;

    @Column(name = "platform_commission_amount", precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal platformCommissionAmount = BigDecimal.ZERO;

    @Column(name = "taxable_base_amount", precision = 18, scale = 4)
    private BigDecimal taxableBaseAmount;

    @Column(name = "withholding_rate", precision = 7, scale = 4)
    private BigDecimal withholdingRate;

    @Column(name = "withholding_amount", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal withholdingAmount = BigDecimal.ZERO;

    @Column(name = "net_payable_reward_amount", nullable = false, precision = 18, scale = 4)
    private BigDecimal netPayableRewardAmount;

    @Column(name = "currency", nullable = false, length = 3)
    @Builder.Default
    private String currency = "USD";

    @Column(name = "missing_requirements", columnDefinition = "TEXT")
    private String missingRequirements;

    @Column(name = "compliance_notes", columnDefinition = "TEXT")
    private String complianceNotes;

    @Column(name = "classified_at")
    private LocalDateTime classifiedAt;

    @Column(name = "cleared_at")
    private LocalDateTime clearedAt;

    @Column(name = "cleared_by_user_id")
    private Long clearedByUserId;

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
        if (classificationStatus == null) classificationStatus = TaxClassificationStatus.CLASSIFICATION_PENDING;
        if (withholdingAmount == null) withholdingAmount = BigDecimal.ZERO;
        if (platformCommissionAmount == null) platformCommissionAmount = BigDecimal.ZERO;
        if (currency == null) currency = "USD";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
