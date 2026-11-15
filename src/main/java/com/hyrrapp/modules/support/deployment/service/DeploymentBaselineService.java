package com.hyrrapp.modules.support.deployment.service;

import com.hyrrapp.modules.support.deployment.dto.*;

import java.util.List;
import java.util.Optional;

public interface DeploymentBaselineService {
    DeploymentSummaryDto getSummary();
    List<DeployableUnitDto> getAllDeployableUnits();
    Optional<DeployableUnitDto> getDeployableUnitById(String id);
    List<InfrastructureDependencyDto> getInfrastructureDependencies();
    List<EnvironmentComparisonDto> getEnvironments();
    DeploymentValidationReportDto validateDeploymentConfiguration();
}

