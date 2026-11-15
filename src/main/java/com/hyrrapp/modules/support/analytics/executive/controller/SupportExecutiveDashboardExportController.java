package com.hyrrapp.modules.support.analytics.executive.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.analytics.executive.dto.*;
import com.hyrrapp.modules.support.analytics.executive.service.SupportExecutiveDashboardExportService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * REST API Controller for Module 100 - Executive Dashboards, Company-Level Reports & Auditable Data Exports.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/support/analytics/executive")
@RequiredArgsConstructor
public class SupportExecutiveDashboardExportController {

    private final SupportExecutiveDashboardExportService exportService;
    private final SupportSecurityEvaluator supportSecurity;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurity.canViewExecutiveDashboard()")
    public ResponseEntity<ExecutiveDashboardOverviewDto> getExecutiveOverview(
            @RequestParam(required = false, defaultValue = "LAST_30_DAYS") String preset,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(exportService.getExecutiveOverview(preset, startDate, endDate, companyId, authorizedScope));
    }

    @GetMapping("/company-health")
    @PreAuthorize("@supportSecurity.canViewExecutiveDashboard()")
    public ResponseEntity<List<CompanySupportHealthDto>> getCompanyHealthCards(
            @RequestParam(required = false) String companyId) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        return ResponseEntity.ok(exportService.getCompanyHealthCards(authorizedScope));
    }

    @GetMapping("/reports")
    @PreAuthorize("@supportSecurity.canViewCompanySupportReports()")
    public ResponseEntity<CompanySupportReportResponse> getCompanyReport(
            @RequestParam(required = false, defaultValue = "EXECUTIVE_SUMMARY") String reportType,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String queueId,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "20") int size) {

        String authorizedScope = resolveAuthorizedScope(companyId);
        CompanySupportReportRequest request = CompanySupportReportRequest.builder()
                .reportType(reportType)
                .companyId(companyId)
                .startDate(startDate)
                .endDate(endDate)
                .department(department)
                .queueId(queueId)
                .page(page)
                .size(size)
                .build();
        return ResponseEntity.ok(exportService.getCompanyReport(request, authorizedScope));
    }

    @PostMapping("/exports")
    @PreAuthorize("@supportSecurity.canCreateSupportExports()")
    public ResponseEntity<ExportRequestSummaryDto> createExportRequest(
            @Valid @RequestBody CreateExportRequest request) {

        UserPrincipal principal = resolvePrincipal();
        String requestedScope = request != null ? (request.getCompanyScope() != null ? request.getCompanyScope() : request.getCompanyId()) : null;
        String authorizedScope = resolveAuthorizedScope(requestedScope);
        return ResponseEntity.ok(exportService.createExportRequest(request, principal, authorizedScope));
    }

    @GetMapping("/exports")
    @PreAuthorize("@supportSecurity.canViewCompanySupportReports()")
    public ResponseEntity<List<ExportRequestSummaryDto>> listExportRequests() {
        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedScope(null);
        return ResponseEntity.ok(exportService.listExportRequests(principal, authorizedScope));
    }

    @GetMapping("/exports/{exportId}")
    @PreAuthorize("@supportSecurity.canViewCompanySupportReports()")
    public ResponseEntity<ExportRequestSummaryDto> getExportStatus(@PathVariable String exportId) {
        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedScope(null);
        return ResponseEntity.ok(exportService.getExportStatus(exportId, principal, authorizedScope));
    }

    @GetMapping("/exports/{exportId}/download")
    @PreAuthorize("@supportSecurity.canDownloadSupportExports()")
    public ResponseEntity<byte[]> downloadExport(@PathVariable String exportId) {
        UserPrincipal principal = resolvePrincipal();
        String authorizedScope = resolveAuthorizedScope(null);
        ExportDownloadDto download = exportService.downloadExport(exportId, principal, authorizedScope);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + download.getFilename() + "\"")
                .contentType(MediaType.parseMediaType(download.getContentType()))
                .header("X-Checksum-SHA256", download.getSha256Hash())
                .body(download.getContentBytes());
    }

    @GetMapping("/exports/audit")
    @PreAuthorize("@supportSecurity.canViewExportAuditLogs()")
    public ResponseEntity<List<ExportAuditLogDto>> listExportAuditLogs(
            @RequestParam(required = false) String companyScope) {

        String authorizedScope = resolveAuthorizedScope(companyScope);
        return ResponseEntity.ok(exportService.listExportAuditLogs(companyScope, authorizedScope));
    }

    @GetMapping("/metric-definitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ExecutiveMetricDefinitionDto>> getMetricDefinitions() {
        return ResponseEntity.ok(exportService.getMetricDefinitions());
    }

    // =========================================================================
    // Security and Tenant Scoping Helpers
    // =========================================================================

    private String resolveAuthorizedScope(String requestedCompanyId) {
        if (supportSecurity.canViewGlobalSupportAnalytics()) {
            return "GLOBAL";
        }
        UserPrincipal principal = resolvePrincipal();
        if (principal == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        String userScope = supportSecurity.resolveUserCompanyScope(principal.getId());
        if (userScope == null || userScope.isBlank()) {
            throw new AccessDeniedException("No company scope assigned.");
        }
        if (requestedCompanyId != null && !requestedCompanyId.isBlank() && !requestedCompanyId.equalsIgnoreCase(userScope)) {
            throw new AccessDeniedException("Cross-tenant executive analytics and export access denied.");
        }
        return userScope;
    }

    private UserPrincipal resolvePrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }
}
