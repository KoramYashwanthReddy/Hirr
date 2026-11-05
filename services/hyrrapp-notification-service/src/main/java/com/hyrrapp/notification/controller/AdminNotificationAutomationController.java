package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.automation.*;
import com.hyrrapp.notification.security.NotificationPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({
        "/api/admin/notification-automation",
        "/api/v1/admin/notification-automation"
})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'INTERNAL_SERVICE')")
public class AdminNotificationAutomationController {

    private final NotificationAutomationRuleService ruleService;
    private final NotificationScheduledWorkflowManager scheduledWorkflowManager;

    private static final int MAX_PAGE_SIZE = 100;

    private String resolveActor(Authentication authentication) {
        if (authentication != null) {
            if (authentication.getPrincipal() instanceof NotificationPrincipal principal) {
                return "user:" + principal.getId();
            }
            return authentication.getName();
        }
        return "UNKNOWN";
    }

    private Pageable createPageable(int page, int size, String sortDirection, String defaultField) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(boundedPage, boundedSize, Sort.by(direction, defaultField));
    }

    @PostMapping("/rules")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> createRule(
            @Valid @RequestBody CreateAutomationRuleRequest request,
            Authentication authentication
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        String actor = resolveActor(authentication);
        AutomationRuleResponse response = ruleService.createRule(request, tenantId, actor);
        return ResponseEntity.ok(ApiResponse.success("Automation rule created successfully", response));
    }

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<PageResponse<AutomationRuleResponse>>> listRules(
            @RequestParam(required = false) RuleStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Pageable pageable = createPageable(page, size, sortDirection, "createdAt");
        PageResponse<AutomationRuleResponse> response = ruleService.listRules(tenantId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Automation rules retrieved successfully", response));
    }

    @GetMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> getRuleById(
            @PathVariable Long id
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        AutomationRuleResponse response = ruleService.getRuleById(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Automation rule retrieved successfully", response));
    }

    @PutMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> updateRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAutomationRuleRequest request
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        AutomationRuleResponse response = ruleService.updateRule(id, request, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Automation rule updated successfully", response));
    }

    @PostMapping("/rules/{id}/activate")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> activateRule(
            @PathVariable Long id
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        AutomationRuleResponse response = ruleService.activateRule(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Automation rule activated successfully", response));
    }

    @PostMapping("/rules/{id}/deactivate")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> deactivateRule(
            @PathVariable Long id
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        AutomationRuleResponse response = ruleService.deactivateRule(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Automation rule deactivated successfully", response));
    }

    @DeleteMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRule(
            @PathVariable Long id
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        ruleService.deleteRule(id, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Automation rule archived successfully", null));
    }

    @PostMapping("/rules/{id}/test")
    public ResponseEntity<ApiResponse<RuleEvaluationTestResponse>> testRule(
            @PathVariable Long id,
            @RequestBody RuleEvaluationTestRequest request
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        RuleEvaluationTestResponse response = ruleService.testRule(id, request, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Automation rule dry-run evaluated successfully", response));
    }

    @GetMapping("/rules/{id}/executions")
    public ResponseEntity<ApiResponse<PageResponse<AutomationExecutionResponse>>> getRuleExecutions(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Pageable pageable = createPageable(page, size, sortDirection, "createdAt");
        PageResponse<AutomationExecutionResponse> response = ruleService.getRuleExecutions(id, tenantId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Rule executions retrieved successfully", response));
    }

    @PostMapping("/workflows/schedule")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> scheduleWorkflow(
            @Valid @RequestBody ScheduleWorkflowRequest request
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        AutomationExecutionResponse response = scheduledWorkflowManager.scheduleWorkflow(request, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Workflow scheduled successfully", response));
    }

    @GetMapping("/workflows/scheduled")
    public ResponseEntity<ApiResponse<PageResponse<AutomationExecutionResponse>>> listScheduledWorkflows(
            @RequestParam(required = false) ExecutionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "asc") String sortDirection
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        Pageable pageable = createPageable(page, size, sortDirection, "scheduledTime");
        PageResponse<AutomationExecutionResponse> response = scheduledWorkflowManager.listScheduledWorkflows(tenantId, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Scheduled workflows retrieved successfully", response));
    }

    @DeleteMapping("/workflows/scheduled/{executionId}")
    public ResponseEntity<ApiResponse<Void>> cancelScheduledWorkflow(
            @PathVariable String executionId
    ) {
        Long tenantId = InternalTenantContext.getCompanyId();
        scheduledWorkflowManager.cancelScheduledWorkflow(executionId, tenantId);
        return ResponseEntity.ok(ApiResponse.success("Scheduled workflow cancelled successfully", null));
    }

    @PostMapping("/workflows/trigger-due")
    public ResponseEntity<ApiResponse<Map<String, Object>>> triggerDueScheduledWorkflows() {
        int processed = scheduledWorkflowManager.processDueScheduledWorkflows();
        return ResponseEntity.ok(ApiResponse.success("Processed due scheduled workflows", Map.of("processedCount", processed)));
    }
}

