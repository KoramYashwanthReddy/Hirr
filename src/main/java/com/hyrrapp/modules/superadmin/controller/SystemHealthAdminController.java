package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.superadmin.dto.systemhealth.*;
import com.hyrrapp.modules.superadmin.service.SystemHealthAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/admin/system-health", "/api/app/admin/system-health", "/api/super-admin/system-health", "/api/v1/system-roles/system-health", "/api/system-admin/system-health"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN')")
@RequiredArgsConstructor
public class SystemHealthAdminController {

    private final SystemHealthAdminService systemHealthAdminService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<SystemHealthOverviewDto>> getSystemHealthOverview() {
        SystemHealthOverviewDto overview = systemHealthAdminService.getSystemHealthOverview();
        return ResponseEntity.ok(ApiResponse.success("System health overview retrieved successfully", overview));
    }

    @GetMapping("/services/{serviceName}/logs")
    public ResponseEntity<ApiResponse<SystemLogViewerResponseDto>> getServiceLogs(
            @PathVariable String serviceName) {
        SystemLogViewerResponseDto response = systemHealthAdminService.getServiceLogs(serviceName);
        return ResponseEntity.ok(ApiResponse.success("Service logs retrieved successfully", response));
    }

    @PostMapping("/services/{serviceName}/actions")
    public ResponseEntity<ApiResponse<String>> executeServiceAction(
            @PathVariable String serviceName,
            @RequestParam String actionType) {
        String message = systemHealthAdminService.executeServiceAction(serviceName, actionType);
        return ResponseEntity.ok(ApiResponse.success(message, message));
    }

    @PostMapping("/diagnostic-check")
    public ResponseEntity<ApiResponse<DiagnosticSuiteResponseDto>> runDiagnosticPingSuite() {
        DiagnosticSuiteResponseDto response = systemHealthAdminService.runDiagnosticPingSuite();
        return ResponseEntity.ok(ApiResponse.success("Diagnostic check suite completed successfully", response));
    }

    @GetMapping("/alerts")
    public ResponseEntity<ApiResponse<SystemAlertSettingsDto>> getAlertSettings() {
        SystemAlertSettingsDto settings = systemHealthAdminService.getAlertSettings();
        return ResponseEntity.ok(ApiResponse.success("System alert settings retrieved successfully", settings));
    }

    @PutMapping("/alerts")
    public ResponseEntity<ApiResponse<SystemAlertSettingsDto>> updateAlertSettings(
            @RequestBody SystemAlertSettingsDto request) {
        SystemAlertSettingsDto updated = systemHealthAdminService.updateAlertSettings(request);
        return ResponseEntity.ok(ApiResponse.success("System alert settings updated successfully", updated));
    }

    @GetMapping("/incidents")
    public ResponseEntity<ApiResponse<List<SystemHealthIncidentDto>>> getIncidentAuditTrail(
            @RequestParam(required = false, defaultValue = "ALL") String severityFilter) {
        List<SystemHealthIncidentDto> incidents = systemHealthAdminService.getIncidentAuditTrail(severityFilter);
        return ResponseEntity.ok(ApiResponse.success("Incident audit trail retrieved successfully", incidents));
    }
}
