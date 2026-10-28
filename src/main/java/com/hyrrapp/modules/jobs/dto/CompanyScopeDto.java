package com.hyrrapp.modules.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyScopeDto {
    private Long id;
    private String name;
    private String domain;
    private String status;
    private String industry;
    private long totalJobs;
    private long activeJobs;
}
