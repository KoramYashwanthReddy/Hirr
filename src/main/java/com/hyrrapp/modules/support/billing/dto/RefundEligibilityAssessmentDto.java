package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundEligibilityAssessmentDto {
    private Long transactionId;
    private boolean eligible;
    private String outcome;
    private BigDecimal originalAmount;
    private BigDecimal remainingRefundableAmount;
    private String currency;
    private List<String> reasons;
    private String suggestedPolicyCode;
    private Integer requiredApprovalLevels;
}
