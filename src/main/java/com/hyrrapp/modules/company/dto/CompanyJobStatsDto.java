package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyJobStatsDto {

    private Integer totalJobs;
    private String totalJobsChange;
    private Integer activeJobs;
    private String activeJobsChange;
    private Integer pausedJobs;
    private String pausedJobsChange;
    private Integer closedJobs;
    private String closedJobsChange;
    private Integer draftJobs;
    private Integer pendingApprovalJobs;
    private Integer expiringSoonJobs;
    private Integer totalApplicants;
    private Integer activePipeline;
    private Integer totalHires;
    private Integer quotaUsed;
    private Integer quotaLimit;
    private Integer quotaRemaining;
    private String planName;
}
