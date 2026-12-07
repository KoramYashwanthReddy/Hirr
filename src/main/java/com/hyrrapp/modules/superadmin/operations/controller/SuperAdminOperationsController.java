package com.hyrrapp.modules.superadmin.operations.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationChangeStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import com.hyrrapp.modules.superadmin.operations.service.AdminIncidentService;
import com.hyrrapp.modules.superadmin.operations.service.PlatformConfigurationGovernanceService;
import com.hyrrapp.modules.superadmin.operations.service.SuperAdminOperationsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/admin/operations", "/api/super-admin/operations"})
@RequiredArgsConstructor
public class SuperAdminOperationsController {

    private final SuperAdminOperationsService operationsService;
    private final AdminIncidentService incidentService;
    private final PlatformConfigurationGovernanceService configService;

    // =========================================================================
    // 1. OPERATIONS DASHBOARD OVERVIEW & PRIVILEGED ACCESS
    // =========================================================================

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<OperationsSummaryDto>> getOperationsSummary() {
        OperationsSummaryDto summary = operationsService.getOperationsSummary();
        return ResponseEntity.ok(ApiResponse.success("Operations summary retrieved successfully", summary));
    }

    @GetMapping("/privileged-access/roles")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<List<PrivilegedAccessSummaryDto>>> getPrivilegedAccessRoles() {
        List<PrivilegedAccessSummaryDto> roles = operationsService.getPrivilegedAccessOverview();
        return ResponseEntity.ok(ApiResponse.success("Privileged access overview retrieved successfully", roles));
    }

    @PostMapping("/emergency-controls/toggle")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<Boolean>> toggleEmergencyControl(
            @Valid @RequestBody EmergencyControlToggleRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest httpRequest) {

        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        String ip = httpRequest != null ? httpRequest.getRemoteAddr() : "127.0.0.1";
        boolean result = operationsService.toggleEmergencyControl(request, actor, ip);
        return ResponseEntity.ok(ApiResponse.success("Emergency control updated successfully", result));
    }

    // =========================================================================
    // 2. INCIDENT LIFECYCLE MANAGEMENT
    // =========================================================================

    @GetMapping("/incidents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<AdminIncidentDto>>> listIncidents(
            @RequestParam(required = false) IncidentLifecycleStatus status,
            @RequestParam(required = false) IncidentSeverity severity,
            @RequestParam(required = false) String service,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 100));
        Page<AdminIncidentDto> result = incidentService.listIncidents(status, severity, service, pageable);
        return ResponseEntity.ok(ApiResponse.success("Incidents retrieved successfully", PageResponse.of(result)));
    }

    @GetMapping("/incidents/{incidentId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<AdminIncidentDto>> getIncidentDetails(@PathVariable String incidentId) {
        AdminIncidentDto incident = incidentService.getIncidentById(incidentId);
        return ResponseEntity.ok(ApiResponse.success("Incident retrieved successfully", incident));
    }

    @PostMapping("/incidents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<AdminIncidentDto>> createIncident(
            @Valid @RequestBody CreateIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId,
            @RequestHeader(value = "traceparent", required = false) String traceparent) {

        String actor = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        AdminIncidentDto created = incidentService.createIncident(request, actor, correlationId, traceparent);
        return ResponseEntity.ok(ApiResponse.success("Incident declared successfully", created));
    }

    @PutMapping("/incidents/{incidentId}/status")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<AdminIncidentDto>> updateIncidentStatus(
            @PathVariable String incidentId,
            @Valid @RequestBody UpdateIncidentStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        AdminIncidentDto updated = incidentService.updateIncidentStatus(incidentId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Incident status updated successfully", updated));
    }

    @PutMapping("/incidents/{incidentId}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<AdminIncidentDto>> assignIncident(
            @PathVariable String incidentId,
            @RequestParam String assignedTo,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        AdminIncidentDto updated = incidentService.assignIncident(incidentId, assignedTo, actor);
        return ResponseEntity.ok(ApiResponse.success("Incident assignment updated successfully", updated));
    }

    @PostMapping("/incidents/{incidentId}/timeline")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<AdminIncidentTimelineDto>> addTimelineNote(
            @PathVariable String incidentId,
            @Valid @RequestBody AddIncidentTimelineRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        AdminIncidentTimelineDto note = incidentService.addTimelineNote(incidentId, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Investigation note appended successfully", note));
    }

    // =========================================================================
    // 3. CONFIGURATION GOVERNANCE
    // =========================================================================

    @GetMapping("/configurations")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<PlatformConfigurationChangeDto>>> listConfigurations(
            @RequestParam(required = false) ConfigurationChangeStatus status,
            @RequestParam(required = false) ConfigurationCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(size, 100));
        Page<PlatformConfigurationChangeDto> result = configService.listConfigurations(status, category, pageable);
        return ResponseEntity.ok(ApiResponse.success("Configurations retrieved successfully", PageResponse.of(result)));
    }

    @GetMapping("/configurations/{changeRef}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> getConfiguration(@PathVariable String changeRef) {
        PlatformConfigurationChangeDto change = configService.getConfigurationByRef(changeRef);
        return ResponseEntity.ok(ApiResponse.success("Configuration retrieved successfully", change));
    }

    @PostMapping("/configurations")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> proposeConfiguration(
            @Valid @RequestBody ProposeConfigurationRequest request,
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationId) {

        String actor = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        PlatformConfigurationChangeDto created = configService.proposeConfiguration(request, actor, correlationId);
        return ResponseEntity.ok(ApiResponse.success("Configuration change proposed successfully", created));
    }

    @PostMapping("/configurations/{changeRef}/submit")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> submitForApproval(
            @PathVariable String changeRef,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "admin@hyrrapp.com";
        PlatformConfigurationChangeDto updated = configService.submitForApproval(changeRef, actor);
        return ResponseEntity.ok(ApiResponse.success("Configuration submitted for approval", updated));
    }

    @PostMapping("/configurations/{changeRef}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> approveConfiguration(
            @PathVariable String changeRef,
            @RequestBody(required = false) ApproveConfigurationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        ApproveConfigurationRequest req = request != null ? request : new ApproveConfigurationRequest("Approved by administrator");
        PlatformConfigurationChangeDto approved = configService.approveConfiguration(changeRef, req, actor);
        return ResponseEntity.ok(ApiResponse.success("Configuration approved successfully", approved));
    }

    @PostMapping("/configurations/{changeRef}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> rejectConfiguration(
            @PathVariable String changeRef,
            @Valid @RequestBody RejectConfigurationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformConfigurationChangeDto rejected = configService.rejectConfiguration(changeRef, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Configuration rejected", rejected));
    }

    @PostMapping("/configurations/{changeRef}/publish")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> publishConfiguration(
            @PathVariable String changeRef,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformConfigurationChangeDto published = configService.publishConfiguration(changeRef, actor);
        return ResponseEntity.ok(ApiResponse.success("Configuration published successfully", published));
    }

    @PostMapping("/configurations/{changeRef}/rollback")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<ApiResponse<PlatformConfigurationChangeDto>> rollbackConfiguration(
            @PathVariable String changeRef,
            @Valid @RequestBody RollbackConfigurationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        String actor = principal != null ? principal.getUsername() : "superadmin@hyrrapp.com";
        PlatformConfigurationChangeDto rollbackRequest = configService.rollbackConfiguration(changeRef, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Configuration rollback submitted for approval", rollbackRequest));
    }
}

