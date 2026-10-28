package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminPlatformJobDashboardDto {

    private JobStatsResponse stats;
    private List<CompanyJobActivitySummaryDto> companyActivitySummaries;
    private PlatformQuotaOversightDto quotaOversight;
    private List<SuperAdminJobResponse> recentJobs;
    private long totalModerationCases;
    private long unresolvedComplianceCases;
}
