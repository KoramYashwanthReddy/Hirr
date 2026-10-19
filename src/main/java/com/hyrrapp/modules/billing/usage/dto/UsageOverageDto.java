package com.hyrrapp.modules.billing.usage.dto;

import com.hyrrapp.modules.billing.usage.OverageStatus;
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
public class UsageOverageDto {
    private Long id;
    private Long periodSummaryId;
    private Long billingAccountId;
    private Long subscriptionId;
    private String metricKey;
    private BigDecimal overageQuantity;
    private BigDecimal billableQuantity;
    private BigDecimal unitPrice;
    private String currency;
    private BigDecimal totalCharge;
    private OverageStatus status;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private Long invoiceId;
    private Long invoiceLineId;
    private String notes;
}
