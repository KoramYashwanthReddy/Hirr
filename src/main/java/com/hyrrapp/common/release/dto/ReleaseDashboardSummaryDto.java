package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseDashboardSummaryDto {
    private long totalReleases;
    private long activeDeployments;
    private long productionReleases;
    private long healthyReleasesCount;
    private long verifiedDeploymentsCount;
    private long failedDeploymentsCount;
    private long rollbacksExecutedCount;
    private String latestProductionReleaseVersion;
    private Map<String, String> activeEnvironmentHealth;
}

