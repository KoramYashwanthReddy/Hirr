package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentStatus;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.permission.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing/company/{companyId}/permissions")
@RequiredArgsConstructor
@Slf4j
public class BillingPermissionCustomerController {

    private final BillingPermissionService billingPermissionService;

    @GetMapping("/catalog")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BillingPermissionCatalogItemDto>>> getPermissionCatalog(
            @PathVariable("companyId") Long companyId
    ) {
        List<BillingPermissionCatalogItemDto> catalog = billingPermissionService.getPermissionCatalog();
        return ResponseEntity.ok(ApiResponse.success("Billing permission catalog retrieved", catalog));
    }

    @GetMapping("/effective")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EffectiveBillingPermissionsDto>> getEffectivePermissions(
            @PathVariable("companyId") Long companyId,
            @RequestParam(value = "userId", required = false) Long targetUserId,
            Authentication auth
    ) {
        EffectiveBillingPermissionsDto effective = billingPermissionService.getEffectivePermissions(companyId, targetUserId, auth);
        return ResponseEntity.ok(ApiResponse.success("Effective billing permissions retrieved", effective));
    }

    @GetMapping("/assignments")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BillingPermissionAssignmentDto>>> getAssignments(
            @PathVariable("companyId") Long companyId,
            @RequestParam(value = "status", required = false) BillingPermissionAssignmentStatus status,
            @RequestParam(value = "memberId", required = false) Long memberId,
            Authentication auth
    ) {
        List<BillingPermissionAssignmentDto> assignments = billingPermissionService.getAssignments(companyId, status, memberId, auth);
        return ResponseEntity.ok(ApiResponse.success("Delegated billing permissions retrieved", assignments));
    }

    @PostMapping("/assignments")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BillingPermissionAssignmentDto>>> grantPermissions(
            @PathVariable("companyId") Long companyId,
            @Valid @RequestBody GrantBillingPermissionRequest request,
            Authentication auth
    ) {
        List<BillingPermissionAssignmentDto> granted = billingPermissionService.grantPermissions(companyId, request, auth);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Billing permissions delegated successfully", granted));
    }

    @PostMapping("/assignments/{assignmentId}/revoke")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> revokeAssignment(
            @PathVariable("companyId") Long companyId,
            @PathVariable("assignmentId") Long assignmentId,
            @RequestBody(required = false) RevokeBillingPermissionRequest request,
            Authentication auth
    ) {
        billingPermissionService.revokeAssignment(companyId, assignmentId, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Billing permission assignment revoked successfully", null));
    }

    @GetMapping("/audit-logs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<BillingPermissionAuditLogDto>>> getAuditLogs(
            @PathVariable("companyId") Long companyId,
            Authentication auth
    ) {
        List<BillingPermissionAuditLogDto> auditLogs = billingPermissionService.getAuditLogs(companyId, auth);
        return ResponseEntity.ok(ApiResponse.success("Billing permission audit logs retrieved", auditLogs));
    }
}
