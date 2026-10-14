package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.service.VerificationWorkflowConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/verification-workflows")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class VerificationWorkflowConfigController {

    private final VerificationWorkflowConfigService workflowConfigService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<WorkflowConfigurationDto>>> getAllWorkflows() {
        List<WorkflowConfigurationDto> list = workflowConfigService.getAllWorkflows();
        return ResponseEntity.ok(ApiResponse.success("Verification workflows retrieved", list));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> getWorkflowById(
            @PathVariable Long id,
            @RequestParam(required = false) Integer version) {
        WorkflowConfigurationDto dto = workflowConfigService.getWorkflowById(id, version);
        return ResponseEntity.ok(ApiResponse.success("Verification workflow retrieved", dto));
    }

    @GetMapping("/active")
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> getActiveWorkflow() {
        WorkflowConfigurationDto dto = workflowConfigService.getActiveWorkflow();
        return ResponseEntity.ok(ApiResponse.success("Active verification workflow retrieved", dto));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> createWorkflowDraft(
            @Valid @RequestBody CreateWorkflowDraftRequest request,
            Authentication authentication) {
        String createdBy = authentication != null ? authentication.getName() : "admin";
        WorkflowConfigurationDto dto = workflowConfigService.createWorkflowDraft(request, createdBy);
        return ResponseEntity.ok(ApiResponse.success("Verification workflow draft created", dto));
    }

    @PostMapping("/{id}/versions")
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> createNewVersionDraft(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String summary = body != null ? body.get("changeSummary") : "New draft version";
        String createdBy = authentication != null ? authentication.getName() : "admin";
        WorkflowConfigurationDto dto = workflowConfigService.createNewVersionDraft(id, summary, createdBy);
        return ResponseEntity.ok(ApiResponse.success("New workflow version draft created", dto));
    }

    @PutMapping("/versions/{versionId}/stages")
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> updateVersionStages(
            @PathVariable Long versionId,
            @RequestBody List<WorkflowStageDefinitionDto> stages,
            Authentication authentication) {
        String updatedBy = authentication != null ? authentication.getName() : "admin";
        WorkflowConfigurationDto dto = workflowConfigService.updateVersionStages(versionId, stages, updatedBy);
        return ResponseEntity.ok(ApiResponse.success("Workflow version stages updated", dto));
    }

    @PostMapping("/versions/{versionId}/validate")
    public ResponseEntity<ApiResponse<WorkflowValidationResultDto>> validateWorkflow(
            @PathVariable Long versionId) {
        WorkflowValidationResultDto result = workflowConfigService.validateWorkflowConfiguration(versionId);
        return ResponseEntity.ok(ApiResponse.success("Workflow validation completed", result));
    }

    @PostMapping("/validate-stages")
    public ResponseEntity<ApiResponse<WorkflowValidationResultDto>> validateStageDefinitions(
            @RequestBody List<WorkflowStageDefinitionDto> stages) {
        WorkflowValidationResultDto result = workflowConfigService.validateStageDefinitions(stages);
        return ResponseEntity.ok(ApiResponse.success("Stage definition validation completed", result));
    }

    @PostMapping("/versions/{versionId}/publish")
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> publishWorkflowVersion(
            @PathVariable Long versionId,
            @RequestBody(required = false) PublishWorkflowVersionRequest request,
            Authentication authentication) {
        String publishedBy = authentication != null ? authentication.getName() : "admin";
        WorkflowConfigurationDto dto = workflowConfigService.publishWorkflowVersion(versionId, request, publishedBy);
        return ResponseEntity.ok(ApiResponse.success("Workflow version published successfully", dto));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<WorkflowConfigurationDto>> previewWorkflow(
            @RequestBody(required = false) Map<String, String> body) {
        String companyType = body != null ? body.get("companyType") : null;
        String jurisdiction = body != null ? body.get("jurisdiction") : null;
        String regType = body != null ? body.get("registrationType") : null;
        WorkflowConfigurationDto dto = workflowConfigService.previewWorkflow(companyType, jurisdiction, regType);
        return ResponseEntity.ok(ApiResponse.success("Workflow preview generated", dto));
    }
}
