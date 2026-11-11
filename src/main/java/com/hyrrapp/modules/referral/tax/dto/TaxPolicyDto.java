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
public class TaxPolicyDto {

    private Long id;
    private Long companyId;
    private String policyCode;
    private String policyName;
    private String description;
    private String jurisdiction;
    private RecipientTaxCategory recipientCategory;
    private RewardTaxCategory rewardCategory;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveUntil;
    private TaxPolicyStatus status;
    private Integer currentVersion;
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
    private Long createdByUserId;
    private Long publishedByUserId;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
