package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationWorkflowDefinition;
import com.hyrrapp.modules.company.entity.VerificationWorkflowVersion;

import java.util.List;

public interface VerificationWorkflowConfigService {

    List<WorkflowConfigurationDto> getAllWorkflows();

    WorkflowConfigurationDto getWorkflowById(Long id, Integer versionNumber);

    WorkflowConfigurationDto getActiveWorkflow();

    VerificationWorkflowVersion getActiveWorkflowVersionEntity();

    WorkflowConfigurationDto createWorkflowDraft(CreateWorkflowDraftRequest request, String createdBy);

    WorkflowConfigurationDto createNewVersionDraft(Long definitionId, String changeSummary, String createdBy);

    WorkflowConfigurationDto updateVersionStages(Long versionId, List<WorkflowStageDefinitionDto> stages, String updatedBy);

    WorkflowValidationResultDto validateWorkflowConfiguration(Long versionId);

    WorkflowValidationResultDto validateStageDefinitions(List<WorkflowStageDefinitionDto> stages);

    WorkflowConfigurationDto publishWorkflowVersion(Long versionId, PublishWorkflowVersionRequest request, String publishedBy);

    WorkflowConfigurationDto previewWorkflow(String companyType, String jurisdiction, String registrationType);

    void ensureDefaultWorkflowInitialized();
}
