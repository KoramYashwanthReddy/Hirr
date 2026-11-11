package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxPolicyVersionDto {

    private Long id;
    private Long policyId;
    private Long companyId;
    private Integer versionNumber;
    private String policyCode;
    private String policyName;
    private String jurisdiction;
    private RecipientTaxCategory recipientCategory;
    private RewardTaxCategory rewardCategory;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private WithholdingCalculationMethod calculationMethod;
    private BigDecimal ratePercentage;
    private BigDecimal flatAmount;
    private WithholdingBaseType withholdingBaseType;
    private BigDecimal thresholdAmount;
    private BigDecimal minWithholdingAmount;
    private BigDecimal maxWithholdingAmount;
    private Boolean requiresTaxDocumentation;
    private TaxDocumentationType requiredDocumentationType;
    private String currency;
    private String changeReason;
    private Long createdByUserId;
    private LocalDateTime createdAt;
}
