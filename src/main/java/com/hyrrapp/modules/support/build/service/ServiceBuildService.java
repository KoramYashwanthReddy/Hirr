package com.hyrrapp.modules.support.build.service;

import com.hyrrapp.modules.support.build.dto.*;

import java.util.List;
import java.util.Optional;

public interface ServiceBuildService {
    ServiceBuildSummaryDto getSummary();
    List<ServiceBuildProjectDto> getAllProjects();
    Optional<ServiceBuildProjectDto> getProjectById(String id);
    List<BuildDependencyDto> getAllDependencies();
    BuildConventionDto getBuildConventions();
    List<DependencyBoundaryRuleDto> getBoundaryRules();
    BuildValidationReportDto validateBuildGovernance();
}

