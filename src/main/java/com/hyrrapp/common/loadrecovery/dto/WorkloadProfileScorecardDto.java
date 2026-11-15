package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkloadProfileScorecardDto {
    private String profileCode;
    private String profileName;
    private String status; // PASSED, WARNING, FAILED
    private Integer maxVirtualUsers;
    private Double measuredRps;
    private Double p95LatencyMs;
    private Double errorRate;
    private String resourceSaturationNotes;
}

