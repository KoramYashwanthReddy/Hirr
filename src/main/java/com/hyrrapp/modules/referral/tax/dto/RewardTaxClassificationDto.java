package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import com.hyrrapp.modules.referral.tax.enums.WithholdingBaseType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardTaxClassificationDto {

    private Long id;
    private String classificationReference;
    private Long companyId;
    private Long campaignId;
    private Long referralId;
    private Long applicationId;
    private Long recipientUserId;
    private String rewardObligationReference;
    private Long policyId;
    private Long policyVersionId;
    private String policyCode;
    private TaxClassificationStatus classificationStatus;
    private WithholdingBaseType withholdingBaseType;
    private BigDecimal grossRewardAmount;
    private BigDecimal platformCommissionAmount;
    private BigDecimal taxableBaseAmount;
    private BigDecimal withholdingRate;
    private BigDecimal withholdingAmount;
    private BigDecimal netPayableRewardAmount;
    private String currency;
    private String missingRequirements;
    private String complianceNotes;
    private LocalDateTime classifiedAt;
    private LocalDateTime clearedAt;
    private Long clearedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
