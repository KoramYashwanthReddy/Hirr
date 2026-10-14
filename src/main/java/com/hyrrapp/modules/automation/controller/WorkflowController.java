package com.hyrrapp.modules.automation.controller;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.automation.dto.WorkflowRequest;
import com.hyrrapp.modules.automation.dto.WorkflowResponse;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.service.WorkflowCatalog;
import com.hyrrapp.modules.automation.service.WorkflowService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
@RestController @RequestMapping("/api/v1/workflows") @RequiredArgsConstructor
public class WorkflowController {
    private final WorkflowService service; private final WorkflowCatalog catalog;
    @GetMapping("/catalog") public ApiResponse<Map<String, Object>> catalog() { return ApiResponse.success(Map.of("triggers", catalog.triggers(), "actions", catalog.actions(), "unsupportedActions", List.of(ActionType.SYNC_CALENDAR.name()), "scope", "PERSONAL")); }
    @GetMapping public ApiResponse<List<WorkflowResponse>> list(@AuthenticationPrincipal UserPrincipal p) { return ApiResponse.success(service.list(p)); }
    @GetMapping("/{id}") public ApiResponse<WorkflowResponse> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) { return ApiResponse.success(service.get(p, id)); }
    @PostMapping public ApiResponse<WorkflowResponse> create(@AuthenticationPrincipal UserPrincipal p, @Valid @RequestBody WorkflowRequest q) { return ApiResponse.success("Workflow created", service.create(p, q)); }
    @PutMapping("/{id}") public ApiResponse<WorkflowResponse> update(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id, @Valid @RequestBody WorkflowRequest q) { return ApiResponse.success("Workflow updated", service.update(p, id, q)); }
    @PostMapping("/{id}/activate") public ApiResponse<WorkflowResponse> activate(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) { return ApiResponse.success(service.transition(p, id, "ACTIVE")); }
    @PostMapping("/{id}/pause") public ApiResponse<WorkflowResponse> pause(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) { return ApiResponse.success(service.transition(p, id, "PAUSED")); }
    @PostMapping("/{id}/disable") public ApiResponse<WorkflowResponse> disable(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) { return ApiResponse.success(service.transition(p, id, "DISABLED")); }
    @PostMapping("/{id}/archive") public ApiResponse<WorkflowResponse> archive(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) { return ApiResponse.success(service.transition(p, id, "ARCHIVED")); }
    @GetMapping("/{id}/executions") public ApiResponse<List<AutomationExecutionResponse>> executions(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) { return ApiResponse.success(service.executions(p, id)); }
    @PostMapping("/{id}/executions/{executionId}/retry") public ApiResponse<AutomationExecutionResponse> retry(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id, @PathVariable Long executionId) { return ApiResponse.success("Retry scheduled", service.retry(p, id, executionId)); }
}
