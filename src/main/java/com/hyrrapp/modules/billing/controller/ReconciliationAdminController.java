package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.reconciliation.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/super-admin/billing/reconciliation", "/api/v1/admin/reconciliation"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'FINANCE_ADMIN', 'ADMIN')")
public class ReconciliationAdminController {

    private final ReconciliationOrchestrationService orchestrationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.monitoring.FinancialMonitoringService financialMonitoringService;

    public void setFinancialMonitoringService(com.hyrrapp.modules.billing.monitoring.FinancialMonitoringService financialMonitoringService) {
        this.financialMonitoringService = financialMonitoringService;
    }

    @GetMapping("/monitoring/metrics")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.monitoring.dto.FinancialMonitoringDashboardDto>> getMonitoringMetrics() {
        if (financialMonitoringService == null) {
            return ResponseEntity.ok(ApiResponse.success("Monitoring service initialized", new com.hyrrapp.modules.billing.monitoring.dto.FinancialMonitoringDashboardDto()));
        }
        return ResponseEntity.ok(ApiResponse.success("Financial monitoring metrics retrieved", financialMonitoringService.getFinancialMonitoringDashboard()));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<ReconciliationMetricsDto>> getMetrics() {
        return ResponseEntity.ok(ApiResponse.success("Reconciliation metrics retrieved", orchestrationService.getMetrics()));
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ReconciliationOverviewDto>> getOverview() {
        return ResponseEntity.ok(ApiResponse.success("Reconciliation overview retrieved", orchestrationService.getOverview()));
    }

    @GetMapping("/reports/aging")
    public ResponseEntity<ApiResponse<AgingReportDto>> getAgingReport() {
        return ResponseEntity.ok(ApiResponse.success("Exception aging report retrieved", orchestrationService.getAgingReport()));
    }

    @GetMapping("/runs")
    public ResponseEntity<ApiResponse<PageResponse<ReconciliationRunResponseDto>>> listRuns(
            @RequestParam(required = false) ReconciliationRunStatus status,
            @RequestParam(required = false) ReconciliationRunType runType,
            @RequestParam(required = false) ReconciliationScope scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved",
                orchestrationService.listRuns(status, runType, scope, page, size)));
    }

    @GetMapping("/runs/{id}")
    public ResponseEntity<ApiResponse<ReconciliationRunResponseDto>> getRun(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run details retrieved",
                orchestrationService.getRun(id)));
    }

    @PostMapping("/runs")
    public ResponseEntity<ApiResponse<ReconciliationRunResponseDto>> startRun(
            @RequestBody ReconciliationRunRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run executed",
                orchestrationService.startReconciliationRun(request, actor)));
    }

    @PostMapping("/runs/{id}/retry")
    public ResponseEntity<ApiResponse<ReconciliationRunResponseDto>> retryRun(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run restarted",
                orchestrationService.retryRun(id, actor)));
    }

    @PostMapping("/runs/{id}/cancel")
    public ResponseEntity<ApiResponse<ReconciliationRunResponseDto>> cancelRun(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run cancelled",
                orchestrationService.cancelRun(id, actor)));
    }

    @GetMapping("/discrepancies")
    public ResponseEntity<ApiResponse<PageResponse<ReconciliationDiscrepancyDto>>> listDiscrepancies(
            @RequestParam(required = false) DiscrepancyCategory category,
            @RequestParam(required = false) DiscrepancySeverity severity,
            @RequestParam(required = false) DiscrepancyStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Reconciliation discrepancies retrieved",
                orchestrationService.listDiscrepancies(category, severity, status, search, page, size)));
    }

    @GetMapping("/discrepancies/{id}")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> getDiscrepancy(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Discrepancy details retrieved",
                orchestrationService.getDiscrepancy(id)));
    }

    @GetMapping({"/discrepancies/{id}/remediation-preview", "/discrepancies/{id}/remediation/preview"})
    public ResponseEntity<ApiResponse<RemediationPreviewDto>> previewRemediation(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Remediation dry-run preview generated",
                orchestrationService.previewRemediation(id)));
    }

    @PostMapping({"/discrepancies/{id}/approve-remediation", "/discrepancies/{id}/remediation/approve"})
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> approveRemediation(
            @PathVariable Long id,
            @RequestBody(required = false) RemediationApprovalRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String notes = request != null ? request.getApprovalNotes() : "Approved by administrator";
        return ResponseEntity.ok(ApiResponse.success("Remediation approved",
                orchestrationService.approveRemediation(id, actor, notes)));
    }

    @PostMapping("/discrepancies/{id}/triage")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> triageDiscrepancy(
            @PathVariable Long id,
            @RequestBody TriageRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Discrepancy triaged successfully",
                orchestrationService.triageDiscrepancy(id, request, actor)));
    }

    @PostMapping("/discrepancies/{id}/notes")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> addInvestigationNote(
            @PathVariable Long id,
            @RequestBody InvestigationNoteRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Investigation note recorded",
                orchestrationService.addInvestigationNote(id, request.getNote(), actor)));
    }

    @PostMapping("/discrepancies/{id}/suppress")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> suppressDiscrepancy(
            @PathVariable Long id,
            @RequestBody SuppressionRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Discrepancy suppressed",
                orchestrationService.suppressDiscrepancy(id, request, actor)));
    }

    @PostMapping("/discrepancies/{id}/unsuppress")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> unsuppressDiscrepancy(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Discrepancy unsuppressed",
                orchestrationService.unsuppressDiscrepancy(id, actor)));
    }

    @PostMapping({"/discrepancies/{id}/repair", "/discrepancies/{id}/remediation/execute"})
    public ResponseEntity<ApiResponse<ReconciliationRepairResultDto>> repairDiscrepancy(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Discrepancy repair procedure executed",
                orchestrationService.repairDiscrepancy(id, actor)));
    }

    @PostMapping("/discrepancies/{id}/resolve")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> manuallyResolveDiscrepancy(
            @PathVariable Long id,
            @RequestBody ManualResolutionRequestDto request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Discrepancy status updated",
                orchestrationService.manuallyResolveDiscrepancy(id, request, actor)));
    }

    @PostMapping("/discrepancies/{id}/inquire-provider")
    public ResponseEntity<ApiResponse<ReconciliationRepairResultDto>> inquireProvider(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Gateway inquiry completed",
                orchestrationService.inquireProvider(id, actor)));
    }

    @PostMapping("/discrepancies/{id}/assign")
    public ResponseEntity<ApiResponse<ReconciliationDiscrepancyDto>> assignDiscrepancy(
            @PathVariable Long id,
            @RequestBody java.util.Map<String, String> payload,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String assignedTo = payload != null ? payload.get("assignedTo") : actor;
        TriageRequestDto req = TriageRequestDto.builder().assignedTo(assignedTo).build();
        return ResponseEntity.ok(ApiResponse.success("Discrepancy assigned successfully",
                orchestrationService.triageDiscrepancy(id, req, actor)));
    }

    @GetMapping({"/discrepancies/export", "/export/csv", "/discrepancies/export/csv"})
    public ResponseEntity<byte[]> exportDiscrepancies(
            @RequestParam(required = false) DiscrepancyCategory category,
            @RequestParam(required = false) DiscrepancySeverity severity,
            @RequestParam(required = false) DiscrepancyStatus status) {
        byte[] csv = orchestrationService.exportDiscrepanciesCsv(category, severity, status);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reconciliation_exceptions.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
