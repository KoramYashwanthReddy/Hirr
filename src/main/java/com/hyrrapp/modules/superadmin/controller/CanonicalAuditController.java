package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.AuditIntegrityAndComplianceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Enterprise Canonical Controller for Module 31: Audit, Compliance, and Security Event Service.
 *
 * Provides centralized querying, tamper-evident cryptographic verification, correlation-based
 * security investigations, and formula-injection-safe CSV exports.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/audit/canonical-events", "/api/super-admin/audit-events", "/api/v1/system-roles/audit-events", "/api/system-admin/audit-events"})
@RequiredArgsConstructor
public class CanonicalAuditController {

    private final SuperAdminAuditLogService auditLogService;
    private final SuperAdminAuditLogRepository auditLogRepository;
    private final AuditIntegrityAndComplianceService integrityService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<AuditLogResponse>>> getEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long effectiveTenantId = enforceTenantIsolation(tenantId, principal);

        PageResponse<AuditLogResponse> response = auditLogService.getAuditLogsFiltered(
                page, size, query, action, category, severity, outcome, effectiveTenantId, correlationId, startDate, endDate
        );
        return ResponseEntity.ok(ApiResponse.success("Audit events retrieved successfully", response));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<AuditLogResponse>> getEventById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {

        SuperAdminAuditLog logEntity = auditLogRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Audit event not found with ID: " + id));

        validateEventAccess(logEntity, principal);

        return ResponseEntity.ok(ApiResponse.success("Audit event retrieved successfully", AuditLogResponse.fromEntity(logEntity)));
    }

    @GetMapping("/ref/{eventRef}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<AuditLogResponse>> getEventByRef(
            @PathVariable String eventRef,
            @AuthenticationPrincipal UserPrincipal principal) {

        SuperAdminAuditLog logEntity = auditLogRepository.findByEventRef(eventRef)
                .orElseThrow(() -> new IllegalArgumentException("Audit event not found with reference: " + eventRef));

        validateEventAccess(logEntity, principal);

        return ResponseEntity.ok(ApiResponse.success("Audit event retrieved successfully", AuditLogResponse.fromEntity(logEntity)));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<AuditLogStatsResponse>> getStats() {
        AuditLogStatsResponse stats = auditLogService.getAuditLogStats();
        return ResponseEntity.ok(ApiResponse.success("Audit log statistics retrieved successfully", stats));
    }

    @GetMapping("/integrity/verify")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<AuditIntegrityVerificationResultDto>> verifyIntegrity(
            @RequestParam(defaultValue = "200") int limit) {

        List<SuperAdminAuditLog> logs = auditLogRepository.findAll().stream()
                .sorted((a, b) -> a.getTimestamp().compareTo(b.getTimestamp()))
                .limit(limit)
                .toList();

        AuditIntegrityVerificationResultDto result = integrityService.verifyIntegrity(logs);
        return ResponseEntity.ok(ApiResponse.success("Audit integrity verification completed", result));
    }

    @PostMapping("/export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<byte[]> exportAuditEvents(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long effectiveTenantId = enforceTenantIsolation(tenantId, principal);

        List<SuperAdminAuditLog> logs = auditLogService.getRawLogsForExport(
                query, action, category, severity, effectiveTenantId, startDate, endDate
        );

        byte[] csvData = integrityService.exportToCsv(logs);
        String filename = "HirrApp_Audit_Compliance_Export_" + LocalDate.now() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csvData);
    }

    @GetMapping("/correlations/{correlationId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'AUDIT_ADMIN', 'SECURITY_ADMIN', 'COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getCorrelatedEvents(
            @PathVariable String correlationId) {

        List<SuperAdminAuditLog> logs = auditLogRepository.findByCorrelationIdOrderByTimestampDesc(correlationId);
        List<AuditLogResponse> response = logs.stream().map(AuditLogResponse::fromEntity).toList();
        return ResponseEntity.ok(ApiResponse.success("Correlated audit investigation events retrieved", response));
    }

    private Long enforceTenantIsolation(Long requestedTenantId, UserPrincipal principal) {
        if (principal == null) {
            return requestedTenantId;
        }
        boolean isPlatformAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_SYSTEM_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));

        if (!isPlatformAdmin) {
            Long activeTenantId = TenantContextHolder.getTenantId();
            if (activeTenantId != null) {
                return activeTenantId;
            }
        }
        return requestedTenantId;
    }

    private void validateEventAccess(SuperAdminAuditLog logEntity, UserPrincipal principal) {
        if (principal == null) return;
        boolean isPlatformAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("ROLE_SYSTEM_ADMIN") || a.getAuthority().equals("ROLE_ADMIN"));

        if (!isPlatformAdmin) {
            Long activeTenantId = TenantContextHolder.getTenantId();
            if (activeTenantId != null && (logEntity.getTenantId() == null || !logEntity.getTenantId().equals(activeTenantId))) {
                throw new AccessDeniedException("Forbidden: Access to requested audit event is restricted to your organization.");
            }
        }
    }
}
