package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Operational ATS pipeline metrics derived from canonical application records.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtsPipelineMetricsResponse {

    private long totalApplications;
    private long activeApplications;
    private long terminalApplications;

    private Map<String, Long> statusDistribution;

    private long awaitingReviewCount;   // APPLIED + SCREENING
    private long shortlistedCount;      // SHORTLISTED
    private long interviewStageCount;   // INTERVIEW
    private long offerStageCount;       // OFFER
    private long hiredCount;            // HIRED
    private long rejectedCount;         // REJECTED
    private long withdrawnCount;        // WITHDRAWN

    private long unassignedCount;
    private long overdueCount;          // Active applications with no update in > 14 days
    private long recentlySubmittedCount;// Applications submitted in last 7 days

    private List<RecruiterApplicationMetricDto> recruiterDistribution;
}

