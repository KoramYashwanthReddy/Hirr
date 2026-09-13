package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceReportResponse {
    private LocalDate from;
    private LocalDate to;
    private long totalApplications;
    private long interviewCount;
    private long offerCount;
    private BigDecimal overallConversionRate;
    private List<StatusAnalyticsResponse> statusBreakdown;
    private List<CompanyAnalyticsResponse> companyBreakdown;
}
