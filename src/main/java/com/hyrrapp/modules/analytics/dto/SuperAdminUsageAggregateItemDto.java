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
public class SuperAdminUsageAggregateItemDto {
    private Long companyId;
    private String companyName;
    private String companyDomain;
    private String planCode;
    private String planName;
    private long activeJobsCount;
    private long activeJobsLimit;
    private long activeJobsRemaining;
    @Builder.Default
    private BigDecimal percentageConsumed = BigDecimal.ZERO;
    private long totalApplications;
    private long totalInterviews;
    private String status;
}
