package com.hyrrapp.modules.support.automation.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.automation.dto.*;
import com.hyrrapp.modules.support.automation.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/automation")
@RequiredArgsConstructor
public class SupportWorkflowAutomationController {

    private final AutomationRuleService ruleService;
    private final AutomationExecutionService executionService;
    private final AutomationMetadataService metadataService;
    private final AutomationDashboardService dashboardService;

    // -------------------------------------------------------------------------
    // 1. Dashboard & Metadata
    // -------------------------------------------------------------------------
    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<AutomationDashboardDto> getDashboard(
            @RequestParam(name = "companyId", required = false) String companyId) {
        return ResponseEntity.ok(dashboardService.getDashboard(companyId));
    }

    @GetMapping("/metadata")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<AutomationMetadataRegistryDto> getMetadataRegistry() {
        return ResponseEntity.ok(metadataService.getMetadataRegistry());
    }

    // -------------------------------------------------------------------------
    // 2. Automation Rules Management
    // -------------------------------------------------------------------------
    @GetMapping("/rules")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<Page<AutomationRuleDto>> searchRules(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "triggerType", required = false) String triggerType,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(ruleService.searchRules(companyId, status, triggerType, pageable));
    }

    @GetMapping("/rules/{ruleId}")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<AutomationRuleDto> getRule(@PathVariable("ruleId") String ruleId) {
        return ResponseEntity.ok(ruleService.getRule(ruleId));
    }

    @PostMapping("/rules")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<AutomationRuleDto> createDraft(
            @Valid @RequestBody CreateRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ruleService.createDraft(request, principal));
    }

    @PutMapping("/rules/{ruleId}")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<AutomationRuleDto> updateDraft(
            @PathVariable("ruleId") String ruleId,
            @Valid @RequestBody UpdateRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.updateDraft(ruleId, request, principal));
    }

    @PostMapping("/rules/{ruleId}/clone")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<AutomationRuleDto> cloneRule(
            @PathVariable("ruleId") String ruleId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String newName = payload != null ? payload.get("newName") : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ruleService.cloneRule(ruleId, newName, principal));
    }

    @PostMapping("/rules/{ruleId}/validate")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<RuleValidationResultDto> validateRule(@PathVariable("ruleId") String ruleId) {
        return ResponseEntity.ok(ruleService.validateRule(ruleId));
    }

    @PostMapping("/rules/{ruleId}/submit")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<AutomationRuleDto> submitForApproval(
            @PathVariable("ruleId") String ruleId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.submitForApproval(ruleId, principal));
    }

    @PostMapping("/rules/{ruleId}/review")
    @PreAuthorize("@supportSecurity.canApproveAutomationRule()")
    public ResponseEntity<AutomationRuleDto> reviewRule(
            @PathVariable("ruleId") String ruleId,
            @Valid @RequestBody ReviewRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.reviewRule(ruleId, request, principal));
    }

    @PostMapping("/rules/{ruleId}/publish")
    @PreAuthorize("@supportSecurity.canPublishAutomationRule()")
    public ResponseEntity<AutomationRuleDto> publishRule(
            @PathVariable("ruleId") String ruleId,
            @RequestBody(required = false) PublishRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.publishRule(ruleId, request, principal));
    }

    @PostMapping("/rules/{ruleId}/pause")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<AutomationRuleDto> pauseRule(
            @PathVariable("ruleId") String ruleId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.pauseRule(ruleId, principal));
    }

    @PostMapping("/rules/{ruleId}/resume")
    @PreAuthorize("@supportSecurity.canCreateAutomationRule()")
    public ResponseEntity<AutomationRuleDto> resumeRule(
            @PathVariable("ruleId") String ruleId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.resumeRule(ruleId, principal));
    }

    @PostMapping("/rules/{ruleId}/retire")
    @PreAuthorize("@supportSecurity.canPublishAutomationRule()")
    public ResponseEntity<AutomationRuleDto> retireRule(
            @PathVariable("ruleId") String ruleId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ruleService.retireRule(ruleId, principal));
    }

    @GetMapping("/rules/{ruleId}/versions")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<List<AutomationRuleVersionDto>> getRuleVersions(@PathVariable("ruleId") String ruleId) {
        return ResponseEntity.ok(ruleService.getRuleVersions(ruleId));
    }

    @GetMapping("/rules/{ruleId}/versions/{versionNumber}")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<AutomationRuleVersionDto> getRuleVersion(
            @PathVariable("ruleId") String ruleId,
            @PathVariable("versionNumber") int versionNumber) {
        return ResponseEntity.ok(ruleService.getRuleVersion(ruleId, versionNumber));
    }

    @GetMapping("/rules/{ruleId}/approvals")
    @PreAuthorize("@supportSecurity.canViewAutomationRules()")
    public ResponseEntity<List<AutomationRuleApprovalDto>> getRuleApprovals(@PathVariable("ruleId") String ruleId) {
        return ResponseEntity.ok(ruleService.getRuleApprovals(ruleId));
    }

    // -------------------------------------------------------------------------
    // 3. Execution, Event Ingestion, Retry/Cancel & Escalation Records
    // -------------------------------------------------------------------------
    @PostMapping("/rules/{ruleId}/execute")
    @PreAuthorize("@supportSecurity.canExecuteAutomationRule()")
    public ResponseEntity<ExecutionResultDto> executeRule(
            @PathVariable("ruleId") String ruleId,
            @Valid @RequestBody ExecutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(executionService.executeRule(ruleId, request, principal));
    }

    @PostMapping("/rules/{ruleId}/dry-run")
    @PreAuthorize("@supportSecurity.canExecuteAutomationRule()")
    public ResponseEntity<DryRunResultDto> dryRun(
            @PathVariable("ruleId") String ruleId,
            @Valid @RequestBody ExecutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(executionService.dryRun(ruleId, request, principal));
    }

    @PostMapping("/events")
    @PreAuthorize("@supportSecurity.canExecuteAutomationRule()")
    public ResponseEntity<List<ExecutionResultDto>> ingestEvent(
            @Valid @RequestBody IngestAutomationEventRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        int depth = request.getChainDepth() != null ? request.getChainDepth() : 1;
        return ResponseEntity.ok(executionService.processEvent(
                request.getTriggerType(),
                request.getEventId(),
                request.getTargetEntityReference(),
                request.getCompanyId(),
                request.getCorrelationId(),
                depth));
    }

    @GetMapping("/executions")
    @PreAuthorize("@supportSecurity.canViewAutomationExecutions()")
    public ResponseEntity<Page<ExecutionResultDto>> searchExecutions(
            @RequestParam(name = "ruleId", required = false) String ruleId,
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "targetRef", required = false) String targetRef,
            @RequestParam(name = "overallOutcome", required = false) String overallOutcome,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(executionService.searchExecutions(ruleId, companyId, targetRef, overallOutcome, pageable));
    }

    @GetMapping("/executions/{executionId}")
    @PreAuthorize("@supportSecurity.canViewAutomationExecutions()")
    public ResponseEntity<ExecutionResultDto> getExecution(@PathVariable("executionId") String executionId) {
        return ResponseEntity.ok(executionService.getExecution(executionId));
    }

    @GetMapping("/executions/{executionId}/actions")
    @PreAuthorize("@supportSecurity.canViewAutomationExecutions()")
    public ResponseEntity<List<ActionExecutionDto>> getActionExecutions(@PathVariable("executionId") String executionId) {
        return ResponseEntity.ok(executionService.getActionExecutions(executionId));
    }

    @PostMapping("/executions/{executionId}/retry")
    @PreAuthorize("@supportSecurity.canExecuteAutomationRule()")
    public ResponseEntity<ExecutionResultDto> retryExecution(
            @PathVariable("executionId") String executionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(executionService.retryExecution(executionId, principal));
    }

    @PostMapping("/executions/{executionId}/cancel")
    @PreAuthorize("@supportSecurity.canExecuteAutomationRule()")
    public ResponseEntity<ExecutionResultDto> cancelExecution(
            @PathVariable("executionId") String executionId,
            @RequestBody(required = false) Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = payload != null ? payload.get("reason") : "Cancelled by administrator";
        return ResponseEntity.ok(executionService.cancelExecution(executionId, reason, principal));
    }

    @GetMapping("/escalations")
    @PreAuthorize("@supportSecurity.canViewAutomationExecutions()")
    public ResponseEntity<List<AutomationEscalationRecordDto>> getEscalationRecords(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "ticketReference", required = false) String ticketReference) {
        return ResponseEntity.ok(executionService.getEscalationRecords(companyId, ticketReference));
    }
}
