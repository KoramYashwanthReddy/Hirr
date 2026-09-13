package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStatsResponse {

    private long totalJobs;
    private long activeJobs;
    private long draftJobs;
    private long pausedJobs;
    private long closedJobs;
    private long suspendedJobs;
}
