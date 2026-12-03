package com.hyrrapp.common.iam.risk;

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

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;

@RestController
@RequestMapping("/api/v1/iam/risk")
@RequiredArgsConstructor
public class AccessRiskController {
    private final AccessRiskService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RiskDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Access risk dashboard retrieved", service.dashboard(tenantId, actor)));
    }

    @GetMapping("/policies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RiskPolicyResponse>>> listPolicies(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Risk detection policies retrieved", service.listPolicies(tenantId, actor)));
    }

    @PostMapping("/policies")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<RiskPolicyResponse>> createPolicy(
            @Valid @RequestBody CreateRiskPolicyRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Risk detection policy created", service.createPolicy(request, actor)));
    }

    @GetMapping("/scans")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<ScanResponse>>> listScans(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Access risk scans retrieved",
                service.listScans(tenantId, page, size, actor)));
    }

    @PostMapping("/scans")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<ScanResponse>> runScan(
            @Valid @RequestBody RunScanRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Access risk scan completed", service.runScan(request, actor)));
    }

    @GetMapping("/findings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<FindingResponse>>> listFindings(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) FindingStatus status,
            @RequestParam(required = false) RiskCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Access risk findings retrieved",
                service.listFindings(tenantId, status, category, page, size, actor)));
    }

    @GetMapping("/findings/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RiskHistoryResponse>>> getFindingHistory(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Access risk finding history retrieved",
                service.getFindingHistory(id, actor)));
    }

    @PostMapping("/findings/{id}/assign")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> assignFinding(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Finding assigned", service.assignFinding(id, request, actor)));
    }

    @PostMapping("/findings/{id}/verify")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> verifyFinding(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Finding verified", service.verifyFinding(id, request, actor)));
    }

    @PostMapping("/findings/{id}/request-remediation")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> requestRemediation(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation requested", service.requestRemediation(id, request, actor)));
    }

    @PostMapping("/findings/{id}/approve-remediation")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> approveRemediation(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation approved", service.approveRemediation(id, request, actor)));
    }

    @PostMapping("/findings/{id}/execute-remediation")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> executeRemediation(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Remediation executed", service.executeRemediation(id, request, actor)));
    }

    @PostMapping("/findings/{id}/false-positive")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> resolveFalsePositive(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Finding resolved as false positive",
                service.resolveFalsePositive(id, request, actor)));
    }

    @PostMapping("/findings/{id}/reopen")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<FindingResponse>> reopenFinding(
            @PathVariable long id,
            @Valid @RequestBody FindingActionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Finding reopened", service.reopenFinding(id, request, actor)));
    }
}
