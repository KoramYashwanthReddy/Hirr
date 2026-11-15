package com.hyrrapp.common.operations.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.operations.dto.*;
import com.hyrrapp.common.operations.service.ProductionOperationsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/v1/operations")
@RequiredArgsConstructor
public class ProductionOperationsController {

    private final ProductionOperationsService operationsService;

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<OpsCatalogDto>> getCatalog() {
        return ResponseEntity.ok(ApiResponse.success("Production operations catalog retrieved successfully", operationsService.getCatalog()));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<OpsSummaryDto>> getSummary() {
        return ResponseEntity.ok(ApiResponse.success("Production operations summary retrieved successfully", operationsService.getSummary()));
    }

    @GetMapping("/checklist")
    public ResponseEntity<ApiResponse<List<OpsChecklistItemDto>>> getChecklist(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String verificationMethod,
            @RequestParam(required = false) Boolean isRequired) {
        return ResponseEntity.ok(ApiResponse.success("Checklist items retrieved successfully",
                operationsService.getChecklistItems(category, verificationMethod, isRequired)));
    }

    @GetMapping("/checklist/{itemId}")
    public ResponseEntity<ApiResponse<OpsChecklistItemDto>> getChecklistItem(@PathVariable String itemId) {
        return ResponseEntity.ok(ApiResponse.success("Checklist item retrieved successfully", operationsService.getChecklistItem(itemId)));
    }

    @GetMapping("/assessments")
    public ResponseEntity<ApiResponse<List<OpsReadinessAssessmentDto>>> listAssessments(
            @RequestParam(required = false) String lifecycleStatus) {
        return ResponseEntity.ok(ApiResponse.success("Assessments retrieved successfully", operationsService.listAssessments(lifecycleStatus)));
    }

    @GetMapping("/assessments/{assessmentId}")
    public ResponseEntity<ApiResponse<OpsReadinessAssessmentDto>> getAssessment(@PathVariable String assessmentId) {
        return ResponseEntity.ok(ApiResponse.success("Assessment retrieved successfully", operationsService.getAssessment(assessmentId)));
    }

    @PostMapping("/assessments")
    public ResponseEntity<ApiResponse<OpsReadinessAssessmentDto>> createAssessment(
            @Valid @RequestBody CreateAssessmentRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Assessment created successfully", operationsService.createAssessment(request, actor, role)));
    }

    @PostMapping("/assessments/{assessmentId}/evaluate")
    public ResponseEntity<ApiResponse<OpsReadinessAssessmentDto>> evaluateAssessment(
            @PathVariable String assessmentId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Assessment evaluated successfully", operationsService.evaluateAssessment(assessmentId, actor, role)));
    }

    @GetMapping("/assessments/{assessmentId}/items")
    public ResponseEntity<ApiResponse<List<OpsReadinessItemResultDto>>> getAssessmentItems(@PathVariable String assessmentId) {
        return ResponseEntity.ok(ApiResponse.success("Assessment items retrieved successfully", operationsService.getAssessmentItemResults(assessmentId)));
    }

    @PutMapping("/assessments/{assessmentId}/items/{itemId}")
    public ResponseEntity<ApiResponse<OpsReadinessItemResultDto>> submitItemResult(
            @PathVariable String assessmentId,
            @PathVariable String itemId,
            @Valid @RequestBody SubmitItemResultRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Assessment item result submitted successfully",
                operationsService.submitItemResult(assessmentId, itemId, request, actor, role)));
    }

    @PostMapping("/assessments/{assessmentId}/approve")
    public ResponseEntity<ApiResponse<OpsReadinessAssessmentDto>> approveAssessment(
            @PathVariable String assessmentId,
            @Valid @RequestBody ApproveAssessmentRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Assessment review completed successfully", operationsService.approveAssessment(assessmentId, request, actor, role)));
    }

    @GetMapping("/runbooks")
    public ResponseEntity<ApiResponse<List<OpsRunbookDto>>> listRunbooks(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success("Runbooks retrieved successfully", operationsService.listRunbooks(category, severity, status)));
    }

    @GetMapping("/runbooks/{runbookId}")
    public ResponseEntity<ApiResponse<OpsRunbookDto>> getRunbook(@PathVariable String runbookId) {
        return ResponseEntity.ok(ApiResponse.success("Runbook retrieved successfully", operationsService.getRunbook(runbookId)));
    }

    @PostMapping("/runbooks")
    public ResponseEntity<ApiResponse<OpsRunbookDto>> createRunbook(
            @Valid @RequestBody CreateRunbookRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Runbook created successfully", operationsService.createRunbook(request, actor, role)));
    }

    @PutMapping("/runbooks/{runbookId}")
    public ResponseEntity<ApiResponse<OpsRunbookDto>> updateRunbook(
            @PathVariable String runbookId,
            @Valid @RequestBody UpdateRunbookRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Runbook updated successfully", operationsService.updateRunbook(runbookId, request, actor, role)));
    }

    @PostMapping("/runbooks/{runbookId}/approve")
    public ResponseEntity<ApiResponse<OpsRunbookDto>> approveRunbook(
            @PathVariable String runbookId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Runbook approved successfully", operationsService.approveRunbook(runbookId, actor, role)));
    }

    @GetMapping("/drills")
    public ResponseEntity<ApiResponse<List<OpsRunbookDrillDto>>> listDrills(
            @RequestParam(required = false) String runbookId,
            @RequestParam(required = false) String drillType,
            @RequestParam(required = false) String outcome) {
        return ResponseEntity.ok(ApiResponse.success("Operational drills retrieved successfully", operationsService.listDrills(runbookId, drillType, outcome)));
    }

    @GetMapping("/drills/{drillId}")
    public ResponseEntity<ApiResponse<OpsRunbookDrillDto>> getDrill(@PathVariable String drillId) {
        return ResponseEntity.ok(ApiResponse.success("Operational drill retrieved successfully", operationsService.getDrill(drillId)));
    }

    @PostMapping("/drills")
    public ResponseEntity<ApiResponse<OpsRunbookDrillDto>> executeDrill(
            @Valid @RequestBody ExecuteDrillRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Operational drill executed successfully", operationsService.executeDrill(request, actor, role)));
    }

    @GetMapping("/exceptions")
    public ResponseEntity<ApiResponse<List<OpsExceptionDto>>> listExceptions(
            @RequestParam(required = false) String assessmentId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success("Operational exceptions retrieved successfully", operationsService.listExceptions(assessmentId, status)));
    }

    @PostMapping("/exceptions")
    public ResponseEntity<ApiResponse<OpsExceptionDto>> createException(
            @Valid @RequestBody CreateExceptionRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Operational exception created successfully", operationsService.createException(request, actor, role)));
    }

    @DeleteMapping("/exceptions/{exceptionId}")
    public ResponseEntity<ApiResponse<OpsExceptionDto>> revokeException(
            @PathVariable String exceptionId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Operational exception revoked successfully", operationsService.revokeException(exceptionId, actor, role)));
    }

    @GetMapping("/risks")
    public ResponseEntity<ApiResponse<List<OpsRiskDto>>> listRisks(
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(ApiResponse.success("Operational risks retrieved successfully", operationsService.listRisks(severity, status)));
    }

    @PostMapping("/risks")
    public ResponseEntity<ApiResponse<OpsRiskDto>> createRisk(
            @Valid @RequestBody CreateRiskRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Operational risk logged successfully", operationsService.createRisk(request, actor, role)));
    }

    @PutMapping("/risks/{riskId}/status")
    public ResponseEntity<ApiResponse<OpsRiskDto>> updateRiskStatus(
            @PathVariable String riskId,
            @RequestParam String status,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        String role = extractRoles(authentication);
        return ResponseEntity.ok(ApiResponse.success("Operational risk status updated successfully", operationsService.updateRiskStatus(riskId, status, actor, role)));
    }

    private String extractRoles(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null || authentication.getAuthorities().isEmpty()) {
            return "ROLE_USER";
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));
    }
}
