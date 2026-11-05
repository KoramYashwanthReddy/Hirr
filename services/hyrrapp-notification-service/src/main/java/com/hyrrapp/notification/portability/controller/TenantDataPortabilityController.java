package com.hyrrapp.notification.portability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.portability.dto.TenantImportResultDto;
import com.hyrrapp.notification.portability.dto.TenantPortabilityPackageDto;
import com.hyrrapp.notification.portability.service.NotificationDataPortabilityService;
import com.hyrrapp.notification.security.NotificationPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/tenant/portability", "/api/v1/tenant/portability"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class TenantDataPortabilityController {

    private final NotificationDataPortabilityService portabilityService;

    @GetMapping("/export")
    public ResponseEntity<ApiResponse<TenantPortabilityPackageDto>> exportTenantData(
            @AuthenticationPrincipal NotificationPrincipal principal
    ) {
        Long tenantId = resolveTenantId(principal);
        String actor = principal != null ? principal.getUsername() : "TENANT_ADMIN";
        TenantPortabilityPackageDto packageDto = portabilityService.exportTenantData(tenantId, actor);
        return ResponseEntity.ok(ApiResponse.success("Tenant configuration exported successfully", packageDto));
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<TenantImportResultDto>> validatePackage(
            @Valid @RequestBody TenantPortabilityPackageDto packageDto
    ) {
        TenantImportResultDto result = portabilityService.validateTenantPackage(packageDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/import")
    public ResponseEntity<ApiResponse<TenantImportResultDto>> importTenantData(
            @AuthenticationPrincipal NotificationPrincipal principal,
            @Valid @RequestBody TenantPortabilityPackageDto packageDto
    ) {
        Long tenantId = resolveTenantId(principal);
        String actor = principal != null ? principal.getUsername() : "TENANT_ADMIN";
        TenantImportResultDto result = portabilityService.importTenantData(tenantId, packageDto, actor);
        return ResponseEntity.ok(ApiResponse.success("Tenant configuration imported successfully", result));
    }

    private Long resolveTenantId(NotificationPrincipal principal) {
        if (principal != null && principal.getCompanyId() != null) {
            return principal.getCompanyId();
        }
        Long contextTenant = InternalTenantContext.getCompanyId();
        if (contextTenant != null) {
            return contextTenant;
        }
        throw new AccessDeniedException("Authenticated principal has no associated tenant/company context");
    }
}

