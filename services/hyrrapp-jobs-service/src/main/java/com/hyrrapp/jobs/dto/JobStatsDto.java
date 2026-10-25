package com.hyrrapp.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStatsDto {
    private Long companyId;
    private long totalJobs;
    private long activeJobs;
    private long draftJobs;
    private long closedJobs;
    private long archivedJobs;
}
