package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyUsageMetricsDto {
    private Long companyId;
    private Long billingAccountId;
    private String planCode;
    private String planName;
    private long activeJobsCount;
    private long activeJobsLimit; // -1 if unlimited
    private long activeJobsRemaining;
    @Builder.Default
    private BigDecimal activeJobsPercentageConsumed = BigDecimal.ZERO;
    private long totalApplicationsMetered;
    private long totalInterviewsMetered;
    private String billingInterval;
    private boolean isQuotaEnforced;
}
