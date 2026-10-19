package com.hyrrapp.modules.billing.usage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PeriodCloseRequest {
    private Long billingAccountId;
    private Long companyId;
    private Long subscriptionId;
    private String metricKey;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String idempotencyKey;
    @Builder.Default
    private Boolean forceClose = false;
    private String notes;
}
