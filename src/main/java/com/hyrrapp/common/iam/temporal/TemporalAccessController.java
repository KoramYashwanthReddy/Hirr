package com.hyrrapp.common.iam.temporal;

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

import static com.hyrrapp.common.iam.temporal.TemporalAccessModels.*;

@RestController
@RequestMapping("/api/v1/iam/temporal-access")
@RequiredArgsConstructor
public class TemporalAccessController {
    private final TemporalAccessService service;

    @GetMapping("/dashboard")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TemporalAccessDashboardResponse>> dashboard(
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access dashboard retrieved",
                service.dashboard(tenantId, actor)));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<TemporalAccessResponse>>> list(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) TemporalStatus status,
            @RequestParam(required = false) AccessTier tier,
            @RequestParam(required = false) Long principalId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access requests retrieved",
                service.list(tenantId, status, tier, principalId, page, size, actor)));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<TemporalAccessHistoryResponse>>> history(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access lifecycle history retrieved",
                service.history(id, actor)));
    }

    @GetMapping("/{id}/evaluate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<TemporalDecisionResponse>> evaluate(
            @PathVariable long id,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access decision evaluated",
                service.evaluateAtDecisionTime(id, actor)));
    }

    @PostMapping
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<TemporalAccessResponse>> create(
            @Valid @RequestBody CreateTemporalAccessRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access request created",
                service.createRequest(request, actor)));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<TemporalAccessResponse>> approve(
            @PathVariable long id,
            @Valid @RequestBody ApproveTemporalAccessRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access approval processed",
                service.approve(id, request, actor)));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<TemporalAccessResponse>> reject(
            @PathVariable long id,
            @Valid @RequestBody RejectTemporalAccessRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access request rejected",
                service.reject(id, request, actor)));
    }

    @PostMapping("/{id}/renew")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<TemporalAccessResponse>> renew(
            @PathVariable long id,
            @Valid @RequestBody RenewTemporalAccessRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access renewal/extension requested",
                service.requestRenewal(id, request, actor)));
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<TemporalAccessResponse>> revoke(
            @PathVariable long id,
            @Valid @RequestBody RevokeTemporalAccessRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access revoked",
                service.revoke(id, request, actor)));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<TemporalAccessResponse>> cancel(
            @PathVariable long id,
            @Valid @RequestBody CancelTemporalAccessRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Temporal access cancelled",
                service.cancel(id, request, actor)));
    }

    @PostMapping("/lifecycle/run")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<LifecycleBatchResult>> runLifecycle() {
        return ResponseEntity.ok(ApiResponse.success("Temporal access lifecycle batch executed",
                service.processScheduledLifecycle(Instant.now())));
    }
}
