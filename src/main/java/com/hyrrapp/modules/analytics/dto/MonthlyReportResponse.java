package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyReportResponse {
    private int year;
    private int month;
    private String periodLabel;
    private long totalApplications;
    private long interviewsScheduled;
    private long offersReceived;
    private long rejectionsReceived;
    private List<CompanyAnalyticsResponse> topCompanies;
    private List<JobTitleAnalyticsResponse> topJobTitles;
    private List<TrendPointResponse> dailyTrend;
    private Instant generatedAt;
}
