package com.hyrrapp.common.iam.jml;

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

import static com.hyrrapp.common.iam.jml.JmlModels.*;

@RestController
@RequestMapping("/api/v1/iam/jml")
@RequiredArgsConstructor
public class JmlLifecycleController {
    private final JmlLifecycleService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JmlDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML lifecycle dashboard retrieved", service.dashboard(tenantId, actor)));
    }

    @GetMapping("/cases")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JmlCaseResponse>>> listCases(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) JmlCaseType caseType,
            @RequestParam(required = false) JmlCaseStatus status,
            @RequestParam(required = false) Long principalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML cases retrieved",
                service.listCases(tenantId, caseType, status, principalId, page, size, actor)));
    }

    @PostMapping("/cases")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<JmlCaseResponse>> createCase(
            @Valid @RequestBody CreateJmlCaseRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML lifecycle case created", service.createCase(request, actor)));
    }

    @PostMapping("/cases/{id}/approve")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<JmlCaseResponse>> approve(
            @PathVariable long id,
            @Valid @RequestBody ApproveJmlCaseRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML case approved", service.approveCase(id, request, actor)));
    }

    @PostMapping("/cases/{id}/reject")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<JmlCaseResponse>> reject(
            @PathVariable long id,
            @Valid @RequestBody RejectJmlCaseRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML case rejected", service.rejectCase(id, request, actor)));
    }

    @PostMapping("/cases/{id}/execute")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<JmlCaseResponse>> execute(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML case execution processed", service.executeCase(id, actor)));
    }

    @PostMapping("/cases/{id}/verify")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<JmlCaseResponse>> verify(
            @PathVariable long id,
            @Valid @RequestBody VerifyJmlCaseRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML case completion verified", service.verifyCompletion(id, request, actor)));
    }

    @GetMapping("/cases/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<JmlHistoryResponse>>> history(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("JML case history retrieved", service.caseHistory(id, actor)));
    }

    @PostMapping("/cases/process-scheduled")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<Integer>> processScheduled() {
        return ResponseEntity.ok(ApiResponse.success("Scheduled JML transitions processed",
                service.processScheduledTransitions(Instant.now())));
    }
}
