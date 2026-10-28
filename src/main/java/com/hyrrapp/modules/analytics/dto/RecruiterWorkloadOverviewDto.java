package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterWorkloadOverviewDto {
    private Long companyId;
    private String period;
    @Builder.Default
    private List<RecruiterWorkloadSummaryDto> recruiters = new ArrayList<>();
    private long totalAssignedJobs;
    private long totalAssignedApplications;
    private long totalPendingReviews;
    private long totalScheduledInterviews;
}
