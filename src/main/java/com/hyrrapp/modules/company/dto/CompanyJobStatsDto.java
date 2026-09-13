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
}
