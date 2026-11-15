package com.hyrrapp.modules.support.workflow.controller;

import com.hyrrapp.modules.support.workflow.dto.*;
import com.hyrrapp.modules.support.workflow.service.WorkflowConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/admin/configurations")
@RequiredArgsConstructor
public class WorkflowConfigurationController {

    private final WorkflowConfigurationService workflowService;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<WorkflowAdminOverviewDto> getOverview(
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(workflowService.getOverview(companyScope));
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<List<WorkflowConfigurationDto>> listConfigurations(
            @RequestParam(required = false) String configType,
            @RequestParam(required = false) String lifecycleState,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(workflowService.listConfigurations(configType, lifecycleState, companyScope));
    }

    @GetMapping("/{configId}")
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<WorkflowConfigurationDto> getConfigurationById(@PathVariable String configId) {
        return workflowService.getConfigurationById(configId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")
    public ResponseEntity<WorkflowConfigurationDto> createConfiguration(
            @Valid @RequestBody CreateWorkflowConfigurationRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        WorkflowConfigurationDto created = workflowService.createConfiguration(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{configId}/draft")
    @PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")
    public ResponseEntity<WorkflowConfigurationDto> updateDraft(
            @PathVariable String configId,
            @Valid @RequestBody UpdateDraftConfigurationRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return ResponseEntity.ok(workflowService.updateDraft(configId, request, actor));
    }

    @PostMapping("/{configId}/validate")
    @PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")
    public ResponseEntity<ConfigurationValidationResultDto> validateDraft(
            @PathVariable String configId,
            @RequestBody(required = false) ValidateConfigurationRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return ResponseEntity.ok(workflowService.validateDraft(configId, request, actor));
    }

    @PostMapping("/{configId}/publish")
    @PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")
    public ResponseEntity<PublishConfigurationResultDto> publishConfiguration(
            @PathVariable String configId,
            @Valid @RequestBody PublishConfigurationRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return ResponseEntity.ok(workflowService.publishConfiguration(configId, request, actor));
    }

    @GetMapping("/{configId}/versions")
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<List<ConfigurationVersionSummaryDto>> listVersions(@PathVariable String configId) {
        return ResponseEntity.ok(workflowService.listVersions(configId));
    }

    @GetMapping("/{configId}/versions/{versionNumber}")
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<ConfigurationVersionDetailDto> getVersionDetail(
            @PathVariable String configId,
            @PathVariable int versionNumber) {
        return workflowService.getVersionDetail(configId, versionNumber)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{configId}/compare")
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<VersionComparisonResultDto> compareVersions(
            @PathVariable String configId,
            @RequestParam int sourceVersion,
            @RequestParam(required = false) Integer targetVersion) {
        return ResponseEntity.ok(workflowService.compareVersions(configId, sourceVersion, targetVersion));
    }

    @PostMapping("/{configId}/versions/{versionNumber}/restore")
    @PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")
    public ResponseEntity<RestoreVersionResultDto> restoreVersion(
            @PathVariable String configId,
            @PathVariable int versionNumber,
            @Valid @RequestBody RestoreVersionRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        request.setSourceVersionNumber(versionNumber);
        return ResponseEntity.ok(workflowService.restoreVersion(configId, request, actor));
    }

    @PutMapping("/{configId}/archive")
    @PreAuthorize("@supportSecurity.canManageWorkflowConfiguration()")
    public ResponseEntity<WorkflowConfigurationDto> archiveConfiguration(
            @PathVariable String configId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return ResponseEntity.ok(workflowService.archiveConfiguration(configId, actor));
    }
}

