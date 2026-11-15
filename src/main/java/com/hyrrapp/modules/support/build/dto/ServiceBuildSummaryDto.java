package com.hyrrapp.modules.support.build.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceBuildSummaryDto {
    private String architectureBaseline;
    private String javaVersion;
    private String springBootVersion;
    private int totalProjects;
    private int verifiedProjects;
    private int proposedServices;
    private int existingPlatformServices;
    private int totalDependencies;
    private int totalBoundaryRules;
    private boolean buildHealthy;
    private Map<String, Long> projectsByClassification;
}

