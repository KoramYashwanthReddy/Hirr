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
public class DeployableUnitDto {
    private String id;
    private String name;
    private String repositoryLocation;
    private String buildMethod;
    private String buildArtifact;
    private String runtimeEntryPoint;
    private String runtimeVersion;
    private boolean containerized;
    private String dockerfilePath;
    private int exposedPort;
    private String nonRootUser;
    private String healthCheckLiveness;
    private String healthCheckReadiness;
    private int gracefulShutdownTimeoutSec;
    private List<String> persistenceRequirements;
    private List<String> requiredBackingServices;
    private String status;
}

