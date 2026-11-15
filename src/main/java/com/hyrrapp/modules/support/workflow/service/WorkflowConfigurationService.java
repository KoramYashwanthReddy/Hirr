package com.hyrrapp.modules.support.workflow.service;

import com.hyrrapp.modules.support.admin.dto.SupportAdminAuditLogDto;
import com.hyrrapp.modules.support.workflow.dto.*;

import java.util.List;
import java.util.Optional;

public interface WorkflowConfigurationService {

    WorkflowAdminOverviewDto getOverview(String companyScope);

    List<WorkflowConfigurationDto> listConfigurations(String configType, String lifecycleState, String companyScope);

    Optional<WorkflowConfigurationDto> getConfigurationById(String configId);

    WorkflowConfigurationDto createConfiguration(CreateWorkflowConfigurationRequest request, String actor);

    WorkflowConfigurationDto updateDraft(String configId, UpdateDraftConfigurationRequest request, String actor);

    ConfigurationValidationResultDto validateDraft(String configId, ValidateConfigurationRequest request, String actor);

    PublishConfigurationResultDto publishConfiguration(String configId, PublishConfigurationRequest request, String actor);

    List<ConfigurationVersionSummaryDto> listVersions(String configId);

    Optional<ConfigurationVersionDetailDto> getVersionDetail(String configId, int versionNumber);

    VersionComparisonResultDto compareVersions(String configId, int sourceVersion, Integer targetVersion);

    RestoreVersionResultDto restoreVersion(String configId, RestoreVersionRequest request, String actor);

    WorkflowConfigurationDto archiveConfiguration(String configId, String actor);

    List<SupportAdminAuditLogDto> getAuditLogs(String configId, String action, String actor, int page, int size, String companyScope);
}

