package com.hyrrapp.common.iam.pam;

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

import static com.hyrrapp.common.iam.pam.PrivilegedAccessModels.*;

@RestController
@RequestMapping("/api/v1/iam/pam")
@RequiredArgsConstructor
public class PrivilegedAccessController {
    private final PrivilegedAccessService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PrivilegedDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged access dashboard retrieved",
                service.dashboard(tenantId, actor)));
    }

    @GetMapping("/eligibilities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<EligibilityResponse>>> listEligibilities(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) EligibilityStatus status,
            @RequestParam(required = false) Long principalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged eligibilities retrieved",
                service.listEligibilities(tenantId, status, principalId, page, size, actor)));
    }

    @PostMapping("/eligibilities")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<EligibilityResponse>> createEligibility(
            @Valid @RequestBody CreateEligibilityRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged eligibility granted",
                service.createEligibility(request, actor)));
    }

    @PostMapping("/eligibilities/{id}/revoke")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<EligibilityResponse>> revokeEligibility(
            @PathVariable long id,
            @Valid @RequestBody RevokePrivilegedSessionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged eligibility revoked",
                service.revokeEligibility(id, request, actor)));
    }

    @GetMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<PrivilegedSessionResponse>>> listSessions(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) PamSessionStatus status,
            @RequestParam(required = false) AccessMode mode,
            @RequestParam(required = false) Long principalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged sessions retrieved",
                service.listSessions(tenantId, status, mode, principalId, page, size, actor)));
    }

    @PostMapping("/sessions")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PrivilegedSessionResponse>> requestElevation(
            @Valid @RequestBody CreatePrivilegedSessionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged elevation request created",
                service.requestElevation(request, actor)));
    }

    @PostMapping("/sessions/{id}/approve")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PrivilegedSessionResponse>> submitApproval(
            @PathVariable long id,
            @Valid @RequestBody ApprovalDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged approval decision recorded",
                service.submitApproval(id, request, actor)));
    }

    @PostMapping("/sessions/{id}/activate")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PrivilegedSessionResponse>> activateWithStepUp(
            @PathVariable long id,
            @Valid @RequestBody ActivatePrivilegedSessionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged session activation processed",
                service.activateWithStepUp(id, request, actor)));
    }

    @PostMapping("/sessions/{id}/revoke")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PrivilegedSessionResponse>> revokeSession(
            @PathVariable long id,
            @Valid @RequestBody RevokePrivilegedSessionRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged session revoked",
                service.revokeSession(id, request, actor)));
    }

    @PostMapping("/sessions/{id}/review")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PrivilegedSessionResponse>> submitEmergencyReview(
            @PathVariable long id,
            @Valid @RequestBody EmergencyReviewRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Emergency access review recorded",
                service.submitEmergencyReview(id, request, actor)));
    }

    @GetMapping("/sessions/{id}/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PrivilegedDecisionResponse>> evaluate(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged session decision evaluated",
                service.evaluateAtDecisionTime(id, actor)));
    }

    @GetMapping("/sessions/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<PrivilegedActivityHistoryResponse>>> history(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Privileged activity history retrieved",
                service.sessionHistory(id, actor)));
    }

    @PostMapping("/sessions/expire-due")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<Integer>> expireDue() {
        return ResponseEntity.ok(ApiResponse.success("Elapsed privileged sessions processed",
                service.processScheduledExpiration(Instant.now())));
    }
}
