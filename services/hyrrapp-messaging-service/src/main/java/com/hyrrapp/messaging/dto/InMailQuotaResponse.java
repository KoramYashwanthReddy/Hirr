package com.hyrrapp.messaging.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InMailQuotaResponse {
    private Long userId;
    private Long companyId;
    private String billingCycleMonth;
    private int totalAllowance;
    private int usedCount;
    private int refundedCount;
    private int remainingAllowance;
}
