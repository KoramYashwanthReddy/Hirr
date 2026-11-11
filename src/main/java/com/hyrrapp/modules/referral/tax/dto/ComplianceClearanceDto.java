package com.hyrrapp.modules.referral.tax.dto;

import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplianceClearanceDto {

    private boolean cleared;
    private String classificationReference;
    private String rewardObligationReference;
    private TaxClassificationStatus classificationStatus;
    private BigDecimal grossRewardAmount;
    private BigDecimal withholdingAmount;
    private BigDecimal netPayableRewardAmount;
    private String currency;
    private String blockingReason;
}
