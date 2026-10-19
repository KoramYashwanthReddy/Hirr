package com.hyrrapp.modules.billing.refund.dto;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundEligibilityResponseDto {
    private boolean eligible;
    private Long transactionId;
    private String transactionNo;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long invoiceId;
    private BigDecimal originalAmount;
    private String currency;
    private BigDecimal priorRefundedAmount;
    private BigDecimal reservedAmount;
    private BigDecimal remainingRefundableAmount;
    private PaymentProviderType provider;
    private boolean requiresApproval;
    private BigDecimal approvalThreshold;
    @Builder.Default
    private List<String> rejectionReasons = new ArrayList<>();
}
