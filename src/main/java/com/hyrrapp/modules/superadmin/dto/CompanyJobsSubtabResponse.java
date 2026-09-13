package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.common.api.PageResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyJobsSubtabResponse {
    private long totalJobs;
    private long activeJobs;
    private long closedJobs;
    private long draftJobs;
    private long pausedJobs;
    private PageResponse<CompanyJobSubtabDto> jobs;
}
