package com.hyrrapp.modules.automation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.dto.*;
import com.hyrrapp.modules.automation.entity.WorkflowEmergencyAuditEntity;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.WorkflowLifecycleStatus;
import com.hyrrapp.modules.automation.service.WorkflowCatalog;
import com.hyrrapp.modules.automation.service.WorkflowDryRunService;
import com.hyrrapp.modules.automation.service.WorkflowEmergencyControlService;
import com.hyrrapp.modules.automation.service.WorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/workflows")
public class WorkflowController {

    private final WorkflowService service;
    private final WorkflowCatalog catalog;
    private final WorkflowDryRunService dryRunService;
    private final WorkflowEmergencyControlService emergencyControlService;

    @Autowired
    public WorkflowController(
            WorkflowService service,
            WorkflowCatalog catalog,
            @Autowired(required = false) WorkflowDryRunService dryRunService,
            @Autowired(required = false) WorkflowEmergencyControlService emergencyControlService
    ) {
        this.service = service;
        this.catalog = catalog;
        this.dryRunService = dryRunService;
        this.emergencyControlService = emergencyControlService;
    }

    public WorkflowController(WorkflowService service, WorkflowCatalog catalog) {
        this(service, catalog, null, null);
    }

    @GetMapping("/catalog")
    public ApiResponse<Map<String, Object>> catalog() {
        return ApiResponse.success(Map.of(
                "triggers", catalog.triggers(),
                "actions", catalog.actions(),
                "unsupportedActions", List.of(ActionType.SYNC_CALENDAR.name()),
                "scope", "TENANT_AND_PERSONAL"
        ));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<WorkflowResponse>> list(@AuthenticationPrincipal UserPrincipal p) {
        return ApiResponse.success(service.list(p));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        return ApiResponse.success(service.get(p, id));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<WorkflowResponse>> create(
            @AuthenticationPrincipal UserPrincipal p,
            @Valid @RequestBody WorkflowRequest q) {
        WorkflowResponse response = service.create(p, q);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Workflow created", response));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> update(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowRequest q) {
        return ApiResponse.success("Workflow updated", service.update(p, id, q));
    }

    @PostMapping("/validate")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> validateDefinition(@Valid @RequestBody WorkflowRequest q) {
        return ApiResponse.success(service.validateDefinition(q));
    }

    @PostMapping("/{id}/validate")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> validateWorkflow(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id) {
        return ApiResponse.success(service.validateWorkflow(p, id));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> activate(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        return ApiResponse.success("Workflow activated", service.transition(p, id, "ACTIVE"));
    }

    @PostMapping("/{id}/pause")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> pause(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        return ApiResponse.success("Workflow paused", service.transition(p, id, "PAUSED"));
    }

    @PostMapping("/{id}/resume")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> resume(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        return ApiResponse.success("Workflow resumed", service.transition(p, id, "ACTIVE"));
    }

    @PostMapping("/{id}/disable")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> disable(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        return ApiResponse.success("Workflow disabled", service.transition(p, id, "DISABLED"));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> archive(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        return ApiResponse.success("Workflow archived", service.transition(p, id, "ARCHIVED"));
    }

    // --- Module 33 Lifecycle Transitions ---

    @PostMapping("/{id}/lifecycle")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> transitionLifecycle(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @Valid @RequestBody WorkflowLifecycleTransitionRequest req) {
        return ApiResponse.success("Lifecycle transition applied", service.transitionLifecycle(p, id, req));
    }

    @PostMapping("/{id}/submit-approval")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> submitApproval(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowLifecycleTransitionRequest req) {
        WorkflowLifecycleTransitionRequest r = req != null ? req : new WorkflowLifecycleTransitionRequest();
        r.setTargetStatus(WorkflowLifecycleStatus.READY_FOR_APPROVAL);
        return ApiResponse.success("Submitted for approval", service.transitionLifecycle(p, id, r));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> approve(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowLifecycleTransitionRequest req) {
        WorkflowLifecycleTransitionRequest r = req != null ? req : new WorkflowLifecycleTransitionRequest();
        r.setTargetStatus(WorkflowLifecycleStatus.APPROVED);
        return ApiResponse.success("Workflow approved", service.transitionLifecycle(p, id, r));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> publish(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id) {
        WorkflowLifecycleTransitionRequest r = new WorkflowLifecycleTransitionRequest();
        r.setTargetStatus(WorkflowLifecycleStatus.PUBLISHED);
        return ApiResponse.success("Workflow published", service.transitionLifecycle(p, id, r));
    }

    @PostMapping("/{id}/retire")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowResponse> retire(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowLifecycleTransitionRequest req) {
        WorkflowLifecycleTransitionRequest r = req != null ? req : new WorkflowLifecycleTransitionRequest();
        r.setTargetStatus(WorkflowLifecycleStatus.RETIRED);
        return ApiResponse.success("Workflow retired", service.transitionLifecycle(p, id, r));
    }

    // --- Module 33 Dry Run Engine ---

    @PostMapping("/{id}/dry-run")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowDryRunResultDto> dryRun(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @RequestBody(required = false) WorkflowDryRunRequest request) {
        if (dryRunService == null) {
            throw new IllegalStateException("WorkflowDryRunService is not configured");
        }
        WorkflowDryRunRequest req = request != null ? request : new WorkflowDryRunRequest();
        req.setWorkflowId(id);
        return ApiResponse.success(dryRunService.executeDryRun(req, p));
    }

    @PostMapping("/dry-run")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<WorkflowDryRunResultDto> dryRunAdHoc(
            @AuthenticationPrincipal UserPrincipal p,
            @Valid @RequestBody WorkflowDryRunRequest request) {
        if (dryRunService == null) {
            throw new IllegalStateException("WorkflowDryRunService is not configured");
        }
        return ApiResponse.success(dryRunService.executeDryRun(request, p));
    }

    // --- Module 33 Emergency Controls & Kill Switches ---

    @GetMapping("/emergency/status")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<EmergencyControlStatusDto> getEmergencyStatus(@AuthenticationPrincipal UserPrincipal p) {
        if (emergencyControlService == null) {
            throw new IllegalStateException("WorkflowEmergencyControlService is not configured");
        }
        return ApiResponse.success(emergencyControlService.getEmergencyControlStatus());
    }

    @PostMapping("/emergency/control")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<EmergencyControlStatusDto> updateEmergencyControl(
            @AuthenticationPrincipal UserPrincipal p,
            @Valid @RequestBody UpdateEmergencyControlRequest request) {
        if (emergencyControlService == null) {
            throw new IllegalStateException("WorkflowEmergencyControlService is not configured");
        }
        String actor = p != null && p.getEmail() != null ? p.getEmail() : (p != null ? String.valueOf(p.getId()) : "SUPER_ADMIN");
        return ApiResponse.success(emergencyControlService.updateEmergencyControl(request, actor));
    }

    @GetMapping("/emergency/audit")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<WorkflowEmergencyAuditEntity>> getEmergencyAudits(@AuthenticationPrincipal UserPrincipal p) {
        if (emergencyControlService == null) {
            throw new IllegalStateException("WorkflowEmergencyControlService is not configured");
        }
        return ApiResponse.success(emergencyControlService.listEmergencyAudits());
    }

    // --- Executions ---

    @GetMapping("/{id}/executions")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<AutomationExecutionResponse>> executions(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id) {
        return ApiResponse.success(service.executions(p, id));
    }

    @GetMapping("/{id}/executions/{executionId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AutomationExecutionResponse> getExecution(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @PathVariable Long executionId) {
        return ApiResponse.success(service.getExecution(p, id, executionId));
    }

    @PostMapping("/{id}/executions/{executionId}/retry")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AutomationExecutionResponse> retry(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @PathVariable Long executionId) {
        return ApiResponse.success("Retry scheduled", service.retry(p, id, executionId));
    }

    @PostMapping("/{id}/executions/{executionId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AutomationExecutionResponse> cancel(
            @AuthenticationPrincipal UserPrincipal p,
            @PathVariable Long id,
            @PathVariable Long executionId) {
        return ApiResponse.success("Execution cancelled", service.cancelExecution(p, id, executionId));
    }
}
