package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanChangePreviewResponse {
    private Long subscriptionId;
    private Long currentPlanId;
    private String currentPlanName;
    private Long targetPlanId;
    private String targetPlanName;
    private String changeType; // UPGRADE, DOWNGRADE, LATERAL
    private String changeTiming;
    private BigDecimal currentPrice;
    private BigDecimal targetPrice;
    private BigDecimal prorationAmount;
    private String currency;
    private boolean eligible;
    private String explanation;
    private LocalDateTime effectiveDate;
}
