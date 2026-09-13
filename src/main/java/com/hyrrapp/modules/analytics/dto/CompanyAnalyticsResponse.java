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
public class CompanyAnalyticsResponse {
    private String companyName;
    private long applicationCount;
    private long interviewCount;
    private long offerCount;
    private long rejectionCount;
    private BigDecimal interviewRate;
    private BigDecimal offerRate;
}
