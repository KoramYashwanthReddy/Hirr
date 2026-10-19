package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationAnalyticsResponse {

    private VerificationOverviewReportDto overview;

    @Builder.Default
    private List<VerificationTimeSeriesPointDto> timeSeries = new ArrayList<>();

    @Builder.Default
    private List<VerificationStatusDistributionDto> statusDistribution = new ArrayList<>();

    private VerificationSlaReportDto slaSummary;

    private DocumentCompletenessReportDto documentCompleteness;

    @Builder.Default
    private List<ReviewerWorkloadReportDto> reviewerWorkload = new ArrayList<>();
}
