package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.permission.dto.BillingPermissionCatalogItemDto;
import com.hyrrapp.modules.billing.permission.dto.EffectiveBillingPermissionsDto;
import com.hyrrapp.modules.billing.permission.dto.SuperAdminBillingDelegateDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/billing/admin/permissions", "/api/super-admin/billing/permissions"})
@RequiredArgsConstructor
@Slf4j
public class SuperAdminBillingPermissionController {

    private final BillingPermissionService billingPermissionService;

    @GetMapping("/catalog")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BillingPermissionCatalogItemDto>>> getPlatformCatalog() {
        List<BillingPermissionCatalogItemDto> catalog = billingPermissionService.getPermissionCatalog();
        return ResponseEntity.ok(ApiResponse.success("Platform billing permission catalog retrieved", catalog));
    }

    @GetMapping("/delegates")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<SuperAdminBillingDelegateDto>>> getDelegatesDirectory(
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "hasHighRisk", required = false) Boolean hasHighRisk,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<SuperAdminBillingDelegateDto> directory = billingPermissionService.getSuperAdminDelegatesDirectory(search, hasHighRisk, pageable);
        return ResponseEntity.ok(ApiResponse.success("Billing delegates directory retrieved successfully", directory));
    }

    @GetMapping("/company/{companyId}/effective/{userId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<EffectiveBillingPermissionsDto>> inspectUserPermissions(
            @PathVariable("companyId") Long companyId,
            @PathVariable("userId") Long userId,
            Authentication auth
    ) {
        EffectiveBillingPermissionsDto effective = billingPermissionService.getEffectivePermissions(companyId, userId, auth);
        return ResponseEntity.ok(ApiResponse.success("User effective billing permissions inspected", effective));
    }
}
