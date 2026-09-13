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
public class AnalyticsOverviewResponse {

    private long totalApplications;
    private long activeApplications;
    private long interviews;
    private long completedInterviews;
    private long offers;
    private long rejections;
    private long withdrawals;

    private BigDecimal applicationResponseRate;
    private BigDecimal interviewRate;
    private BigDecimal offerRate;
    private BigDecimal rejectionRate;

    private Double averageTimeToInterviewDays;
    private Double averageTimeToOfferDays;
    private Double averageApplicationsPerWeek;
}
