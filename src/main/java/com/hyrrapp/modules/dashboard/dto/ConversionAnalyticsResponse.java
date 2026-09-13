package com.hyrrapp.modules.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversionAnalyticsResponse {

    private long totalApplications;
    private long screeningApplications;
    private long interviewApplications;
    private long offers;
    private long rejections;
    private BigDecimal interviewRate;
    private BigDecimal offerRate;
}
