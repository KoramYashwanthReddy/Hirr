package com.hyrrapp.modules.billing.usage.dto;

import com.hyrrapp.modules.billing.usage.ReconciliationDiscrepancyType;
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
public class UsageReconciliationLogDto {
    private Long id;
    private Long billingAccountId;
    private String metricKey;
    private Long periodSummaryId;
    private ReconciliationDiscrepancyType discrepancyType;
    private BigDecimal expectedQuantity;
    private BigDecimal actualQuantity;
    private String status;
    private String actionTaken;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}
