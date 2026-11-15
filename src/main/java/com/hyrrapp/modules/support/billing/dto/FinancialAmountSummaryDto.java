package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialAmountSummaryDto {

    private String currency;
    private BigDecimal totalDisputedAmount;
    private BigDecimal totalRefundRequestedAmount;
    private BigDecimal totalRefundCompletedAmount;
    private BigDecimal totalPaymentRecoveredAmount;
}
