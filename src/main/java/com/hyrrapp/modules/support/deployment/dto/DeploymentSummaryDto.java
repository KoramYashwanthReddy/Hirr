package com.hyrrapp.modules.support.deployment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeploymentSummaryDto {
    private String selectedStrategy;
    private String rationale;
    private int totalDeployableUnits;
    private int containerizedUnits;
    private int totalBackingServices;
    private int configuredEnvironments;
    private boolean multiStageBuildEnabled;
    private boolean nonRootExecutionEnforced;
    private boolean gracefulShutdownEnabled;
    private List<String> securitySafeguards;
}

