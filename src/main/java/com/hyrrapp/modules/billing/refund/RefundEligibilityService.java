package com.hyrrapp.modules.billing.refund;

import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;

import java.math.BigDecimal;

public interface RefundEligibilityService {
    RefundEligibilityResponseDto evaluateEligibility(Long transactionId, Long billingAccountId, BigDecimal requestedAmount);
    BigDecimal getRemainingRefundableAmount(Long transactionId);
    BigDecimal getApprovalThreshold();
}
