package com.hyrrapp.modules.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminJobDashboardDto {
    private long totalJobs;
    private long activeJobs;
    private long draftJobs;
    private long pendingApprovalJobs;
    private long pausedJobs;
    private long closedJobs;
    private long expiredJobs;
    private long suspendedJobs;
    private long moderationQueueCount;
    private boolean platformScope;
    private Long selectedCompanyId;
    private String selectedCompanyName;
    private List<CompanyScopeDto> authorizedCompanies;
    private List<AdminJobSummaryDto> recentJobs;
}
