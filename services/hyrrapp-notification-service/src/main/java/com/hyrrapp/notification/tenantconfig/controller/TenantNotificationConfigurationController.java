package com.hyrrapp.notification.tenantconfig.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.tenantconfig.dto.*;
import com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 45: Tenant-Facing Notification Configuration Controller.
 * Exposes self-service endpoints for authorized tenant administrators.
 * Strictly binds tenant operations to authenticated tenant principal to guarantee tenant isolation.
 */
@Slf4j
@RestController
@RequestMapping({"/api/tenant/notification-configuration", "/api/v1/tenant/notification-configuration"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'RECRUITER', 'ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class TenantNotificationConfigurationController {

    private final TenantConfigurationService configurationService;

    @GetMapping
    public ResponseEntity<ApiResponse<EffectiveTenantConfigurationDto>> getEffectiveConfiguration(
            @AuthenticationPrincipal NotificationPrincipal principal
    ) {
        Long tenantId = resolveTenantId(principal);
        EffectiveTenantConfigurationDto effective = configurationService.resolveEffectiveConfiguration(tenantId);
        return ResponseEntity.ok(ApiResponse.success(effective));
    }

    @GetMapping("/overrides")
    public ResponseEntity<ApiResponse<TenantConfigurationDto>> getTenantOverrides(
            @AuthenticationPrincipal NotificationPrincipal principal
    ) {
        Long tenantId = resolveTenantId(principal);
        TenantConfigurationDto overrides = configurationService.getTenantOverrides(tenantId);
        return ResponseEntity.ok(ApiResponse.success(overrides));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<TenantConfigurationDto>> updateTenantConfiguration(
            @AuthenticationPrincipal NotificationPrincipal principal,
            @Valid @RequestBody UpdateTenantConfigurationRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        Long tenantId = resolveTenantId(principal);
        String actor = principal != null ? principal.getEmail() : "TENANT_ADMIN";
        TenantConfigurationDto updated = configurationService.updateTenantConfiguration(
                tenantId, request, actor, request.getChangeReason(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Tenant notification configuration updated successfully", updated));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<TenantConfigurationPreviewResponse>> previewConfiguration(
            @AuthenticationPrincipal NotificationPrincipal principal,
            @Valid @RequestBody UpdateTenantConfigurationRequest request
    ) {
        Long tenantId = resolveTenantId(principal);
        TenantConfigurationPreviewResponse preview = configurationService.previewConfiguration(tenantId, request);
        return ResponseEntity.ok(ApiResponse.success(preview));
    }

    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<TenantConfigurationDto>> resetConfiguration(
            @AuthenticationPrincipal NotificationPrincipal principal,
            @RequestBody(required = false) ResetTenantConfigurationRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        Long tenantId = resolveTenantId(principal);
        String actor = principal != null ? principal.getEmail() : "TENANT_ADMIN";
        String settingName = request != null ? request.getSettingName() : null;
        String reason = request != null ? request.getReason() : "Tenant admin requested reset";

        TenantConfigurationDto resetResult = configurationService.resetTenantConfiguration(
                tenantId, settingName, actor, reason, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Configuration reset successfully", resetResult));
    }

    @GetMapping("/audits")
    public ResponseEntity<ApiResponse<List<TenantConfigurationAuditDto>>> getAuditHistory(
            @AuthenticationPrincipal NotificationPrincipal principal
    ) {
        Long tenantId = resolveTenantId(principal);
        List<TenantConfigurationAuditDto> audits = configurationService.getAuditHistory(tenantId);
        return ResponseEntity.ok(ApiResponse.success(audits));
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

