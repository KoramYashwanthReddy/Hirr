package com.hyrrapp.notification.tenantconfig.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.tenantconfig.dto.*;
import com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 45: SuperAdmin Cross-Tenant Notification Configuration Controller.
 * Exposes privileged administrative endpoints across any tenant.
 * Secured strictly with ROLE_ADMIN, ROLE_SUPERADMIN, ROLE_SUPER_ADMIN.
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/tenant-notification-configurations", "/api/v1/admin/tenant-notification-configurations"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminTenantNotificationConfigurationController {

    private final TenantConfigurationService configurationService;

    @GetMapping("/{tenantId}")
    public ResponseEntity<ApiResponse<EffectiveTenantConfigurationDto>> getEffectiveConfiguration(
            @PathVariable Long tenantId
    ) {
        EffectiveTenantConfigurationDto effective = configurationService.resolveEffectiveConfiguration(tenantId);
        return ResponseEntity.ok(ApiResponse.success(effective));
    }

    @GetMapping("/{tenantId}/overrides")
    public ResponseEntity<ApiResponse<TenantConfigurationDto>> getTenantOverrides(
            @PathVariable Long tenantId
    ) {
        TenantConfigurationDto overrides = configurationService.getTenantOverrides(tenantId);
        return ResponseEntity.ok(ApiResponse.success(overrides));
    }

    @PutMapping("/{tenantId}")
    public ResponseEntity<ApiResponse<TenantConfigurationDto>> updateTenantConfiguration(
            @PathVariable Long tenantId,
            @AuthenticationPrincipal NotificationPrincipal principal,
            @Valid @RequestBody UpdateTenantConfigurationRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        String actor = principal != null ? principal.getEmail() : "SUPER_ADMIN";
        TenantConfigurationDto updated = configurationService.updateTenantConfiguration(
                tenantId, request, actor, request.getChangeReason(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Tenant notification configuration updated by SuperAdmin", updated));
    }

    @PostMapping("/{tenantId}/preview")
    public ResponseEntity<ApiResponse<TenantConfigurationPreviewResponse>> previewConfiguration(
            @PathVariable Long tenantId,
            @Valid @RequestBody UpdateTenantConfigurationRequest request
    ) {
        TenantConfigurationPreviewResponse preview = configurationService.previewConfiguration(tenantId, request);
        return ResponseEntity.ok(ApiResponse.success(preview));
    }

    @PostMapping("/{tenantId}/reset")
    public ResponseEntity<ApiResponse<TenantConfigurationDto>> resetConfiguration(
            @PathVariable Long tenantId,
            @AuthenticationPrincipal NotificationPrincipal principal,
            @RequestBody(required = false) ResetTenantConfigurationRequest request,
            @RequestHeader(value = "X-Correlation-Id", required = false) String correlationId
    ) {
        String actor = principal != null ? principal.getEmail() : "SUPER_ADMIN";
        String settingName = request != null ? request.getSettingName() : null;
        String reason = request != null ? request.getReason() : "SuperAdmin initiated configuration reset";

        TenantConfigurationDto resetResult = configurationService.resetTenantConfiguration(
                tenantId, settingName, actor, reason, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Configuration reset by SuperAdmin", resetResult));
    }

    @GetMapping("/{tenantId}/audits")
    public ResponseEntity<ApiResponse<List<TenantConfigurationAuditDto>>> getAuditHistory(
            @PathVariable Long tenantId
    ) {
        List<TenantConfigurationAuditDto> audits = configurationService.getAuditHistory(tenantId);
        return ResponseEntity.ok(ApiResponse.success(audits));
    }
}

