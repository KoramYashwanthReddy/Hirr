package com.hyrrapp.modules.billing.refund.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundMetricsDto {
    private long totalRequests;
    private long pendingApprovalCount;
    private long processingCount;
    private long succeededCount;
    private long failedCount;
    private long requiresReconciliationCount;
    private long cancelledCount;
    private BigDecimal totalRefundedAmount;
}
