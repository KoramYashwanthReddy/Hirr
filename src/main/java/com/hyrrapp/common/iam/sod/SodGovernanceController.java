package com.hyrrapp.common.iam.sod;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.hyrrapp.common.iam.sod.SodModels.*;

@RestController
@RequestMapping("/api/v1/iam/sod")
@RequiredArgsConstructor
public class SodGovernanceController {
    private final SodGovernanceService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SodDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("SoD governance dashboard retrieved", service.dashboard(tenantId, actor)));
    }

    @GetMapping("/phase09-readiness")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Phase09ReadinessResponse>> phase09Readiness(
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Phase 09 integrated readiness retrieved", service.phase09Readiness(actor)));
    }

    @GetMapping("/rules")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<SodRuleResponse>>> listRules(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) SodRuleStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("SoD rules retrieved", service.listRules(tenantId, status, page, size, actor)));
    }

    @PostMapping("/rules")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<SodRuleResponse>> createRule(
            @Valid @RequestBody CreateSodRuleRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("SoD rule created", service.createRule(request, actor)));
    }

    @GetMapping("/actions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SensitiveActionResponse>>> listActions(
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Sensitive action classifications retrieved", service.listSensitiveActions(actor)));
    }

    @GetMapping("/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<DualControlRequestResponse>>> listRequests(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) DualControlStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Dual-control requests retrieved", service.listRequests(tenantId, status, page, size, actor)));
    }

    @PostMapping("/requests")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<DualControlRequestResponse>> createRequest(
            @Valid @RequestBody CreateDualControlRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Dual-control request created", service.createActionRequest(request, actor)));
    }

    @PostMapping("/requests/{id}/approve")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<DualControlRequestResponse>> approve(
            @PathVariable long id,
            @Valid @RequestBody DualControlApprovalInput input,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Dual-control approval recorded", service.submitApproval(id, input, actor)));
    }

    @PostMapping("/requests/{id}/execute")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<DualControlRequestResponse>> execute(
            @PathVariable long id,
            @Valid @RequestBody ExecuteDualControlInput input,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Dual-control execution processed", service.executeAction(id, input, actor)));
    }

    @GetMapping("/requests/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SodHistoryResponse>>> history(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Dual-control audit history retrieved", service.requestHistory(id, actor)));
    }

    @GetMapping("/conflicts")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<SodConflictResponse>>> listConflicts(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) ConflictStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("SoD conflicts retrieved", service.listConflicts(tenantId, status, page, size, actor)));
    }

    @PostMapping("/conflicts/{id}/remediate")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<SodConflictResponse>> remediate(
            @PathVariable long id,
            @Valid @RequestBody RemediateConflictInput input,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("SoD conflict updated", service.remediateConflict(id, input, actor)));
    }
}
