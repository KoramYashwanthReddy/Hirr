package com.hyrrapp.modules.automation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.dto.WorkflowResponse;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.service.WorkflowCatalog;
import com.hyrrapp.modules.automation.service.WorkflowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/workflows")
@RequiredArgsConstructor
public class WorkflowController {

    private final WorkflowService service;
    private final WorkflowCatalog catalog;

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
