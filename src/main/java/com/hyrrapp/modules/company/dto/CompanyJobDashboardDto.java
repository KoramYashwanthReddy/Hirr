package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyJobDashboardDto {

    private Long companyId;
    private String companyName;
    private CompanyJobStatsDto stats;
    private Map<String, Long> funnelOverview;
    private List<CompanyJobDto> expiringSoonJobs;
    private List<CompanyJobDto> recentJobs;
    private List<JobActivityDto> recentActivity;
    private Map<String, Object> quotaDetails;
}
