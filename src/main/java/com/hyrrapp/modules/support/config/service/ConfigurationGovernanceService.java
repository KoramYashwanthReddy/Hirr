package com.hyrrapp.modules.support.config.service;

import com.hyrrapp.modules.support.config.dto.*;

import java.util.List;
import java.util.Optional;

public interface ConfigurationGovernanceService {
    ConfigurationGovernanceSummaryDto getSummary();
    List<ConfigurationPropertyDto> getAllProperties();
    Optional<ConfigurationPropertyDto> getPropertyById(String id);
    List<EnvironmentConfigDto> getAllEnvironments();
    List<EnvironmentComparisonDto> compareEnvironments();
    List<SecretGovernanceItemDto> getSecretGovernance();
    ConfigurationValidationReportDto validateConfigurationGovernance();
}

