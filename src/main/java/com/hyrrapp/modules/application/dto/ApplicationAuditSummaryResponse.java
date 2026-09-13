package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationAuditSummaryResponse {
    private long totalApplications;
    private int totalGrowthPercent;
    private long underReview;
    private int underReviewGrowthPercent;
    private long shortlisted;
    private int shortlistedGrowthPercent;
    private long rejected;
    private int rejectedGrowthPercent;
    private long inProgress;
    private int inProgressGrowthPercent;
}
