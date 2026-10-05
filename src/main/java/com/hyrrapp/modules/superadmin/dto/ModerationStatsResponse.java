package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationStatsResponse {
    private long reportedUsers;
    private long reportedJobs;
    private long reportedCompanies;
    private long pendingReviews;
    private long pendingCount;
    private long inReviewCount;
    private long resolvedReports;
    private long escalatedCount;
    private long totalReports;
}
