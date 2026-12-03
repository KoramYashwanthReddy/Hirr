package com.hyrrapp.common.iam.remediation;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

import static com.hyrrapp.common.iam.remediation.RemediationModels.*;

@RestController
@RequestMapping("/api/v1/iam/remediation")
@RequiredArgsConstructor
public class RemediationGovernanceController {
    private final RemediationGovernanceService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RemediationDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation governance dashboard retrieved",
                service.dashboard(tenantId, actor)));
    }

    @GetMapping("/cases")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<RemediationCaseResponse>>> listCases(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) RemediationCaseStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation cases retrieved",
                service.listCases(tenantId, status, page, size, actor)));
    }

    @PostMapping("/cases")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> createCase(
            @Valid @RequestBody CreateRemediationCaseRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation case created",
                service.createCase(request, actor)));
    }

    @PostMapping("/cases/from-finding/{findingId}")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> createFromFinding(
            @PathVariable long findingId,
            @RequestParam Instant dueAt,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation case created from finding",
                service.createCaseFromRiskFinding(findingId, dueAt, actor)));
    }

    @PostMapping("/cases/{id}/submit-plan")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> submitPlan(
            @PathVariable long id,
            @Valid @RequestBody RemediationCaseActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation plan submitted",
                service.submitPlan(id, request, actor)));
    }

    @PostMapping("/cases/{id}/approve-plan")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> approvePlan(
            @PathVariable long id,
            @Valid @RequestBody RemediationCaseActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation plan approved",
                service.approvePlan(id, request, actor)));
    }

    @PostMapping("/cases/{id}/execute")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> executeRemediation(
            @PathVariable long id,
            @Valid @RequestBody RemediationCaseActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation executed",
                service.executeRemediation(id, request, actor)));
    }

    @PostMapping("/cases/{id}/verify")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> verifyRemediation(
            @PathVariable long id,
            @Valid @RequestBody RemediationCaseActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation verified and closed",
                service.verifyRemediation(id, request, actor)));
    }

    @PostMapping("/cases/{id}/reopen")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RemediationCaseResponse>> reopenCase(
            @PathVariable long id,
            @Valid @RequestBody RemediationCaseActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation case reopened",
                service.reopenCase(id, request, actor)));
    }

    @GetMapping("/cases/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RemediationHistoryResponse>>> getCaseHistory(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation case history retrieved",
                service.getCaseHistory(id, actor)));
    }

    @GetMapping("/exceptions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<GovernanceExceptionResponse>>> listExceptions(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) ExceptionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Governance exceptions retrieved",
                service.listExceptions(tenantId, status, page, size, actor)));
    }

    @PostMapping("/exceptions")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<GovernanceExceptionResponse>> requestException(
            @Valid @RequestBody RequestExceptionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Governance exception requested",
                service.requestException(request, actor)));
    }

    @PostMapping("/exceptions/{id}/decide")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<GovernanceExceptionResponse>> decideException(
            @PathVariable long id,
            @Valid @RequestBody ExceptionDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Governance exception decision recorded",
                service.decideException(id, request, actor)));
    }

    @PostMapping("/exceptions/{id}/renew")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<GovernanceExceptionResponse>> renewException(
            @PathVariable long id,
            @Valid @RequestBody RenewExceptionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Governance exception renewal requested",
                service.renewException(id, request, actor)));
    }

    @PostMapping("/exceptions/{id}/revoke")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<GovernanceExceptionResponse>> revokeException(
            @PathVariable long id,
            @Valid @RequestBody RemediationCaseActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Governance exception revoked",
                service.revokeException(id, request, actor)));
    }

    @GetMapping("/risk-acceptances")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<RiskAcceptanceResponse>>> listRiskAcceptances(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) RiskAcceptanceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Risk acceptances retrieved",
                service.listRiskAcceptances(tenantId, status, page, size, actor)));
    }

    @PostMapping("/risk-acceptances")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RiskAcceptanceResponse>> requestRiskAcceptance(
            @Valid @RequestBody RequestRiskAcceptanceRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Risk acceptance requested",
                service.requestRiskAcceptance(request, actor)));
    }

    @PostMapping("/risk-acceptances/{id}/decide")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RiskAcceptanceResponse>> approveRiskAcceptance(
            @PathVariable long id,
            @Valid @RequestBody ExceptionDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Risk acceptance decision recorded",
                service.approveRiskAcceptance(id, request, actor)));
    }
}
