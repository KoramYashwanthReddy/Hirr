package com.hyrrapp.modules.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {

    private long totalApplications;
    private long activeApplications;
    private long closedApplications;
    private long interviews;
    private long upcomingInterviews;
    private long completedInterviews;
    private long cancelledInterviews;
    private long rescheduledInterviews;
    private long noShowInterviews;
    private long offers;
    private long rejections;

    // Candidate Profile Completeness (Module 20)
    private Integer profileScore;
    private Integer profileCompletionPercentage;
    private java.util.List<String> incompleteSections;
}
