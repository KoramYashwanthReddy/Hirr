package com.hyrrapp.modules.referral.reconciliation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.reconciliation.dto.*;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import com.hyrrapp.modules.referral.reconciliation.service.BudgetReconciliationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/companies/{companyId}/referral-budget")
@RequiredArgsConstructor
public class BudgetReconciliationController {

    private final BudgetReconciliationService reconciliationService;

    @PostMapping("/reconciliation-runs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationRunDto>> initiateReconciliation(
            @PathVariable Long companyId,
            @RequestBody(required = false) InitiateReconciliationRequest request,
            Authentication authentication) {

        if (request == null) {
            request = new InitiateReconciliationRequest();
        }
        ReconciliationRunDto result = reconciliationService.initiateReconciliation(companyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Budget reconciliation execution finished", result));
    }

    @GetMapping("/reconciliation-runs/{runId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationRunDto>> getReconciliationRun(
            @PathVariable Long companyId,
            @PathVariable Long runId,
            Authentication authentication) {

        ReconciliationRunDto run = reconciliationService.getReconciliationRun(companyId, runId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run retrieved", run));
    }

    @GetMapping("/reconciliation-runs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReconciliationRunDto>>> getReconciliationRuns(
            @PathVariable Long companyId,
            @PageableDefault(size = 20, sort = "startedAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<ReconciliationRunDto> page = reconciliationService.getReconciliationRuns(companyId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved", page));
    }

    @GetMapping("/discrepancies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<ReferralBudgetDiscrepancyDto>>> getDiscrepancies(
            @PathVariable Long companyId,
            @RequestParam(required = false) Long runId,
            @RequestParam(required = false) DiscrepancyInvestigationStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication) {

        Page<ReferralBudgetDiscrepancyDto> page = reconciliationService.getDiscrepancies(companyId, runId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Budget discrepancies retrieved", page));
    }

    @GetMapping("/discrepancies/{discrepancyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralBudgetDiscrepancyDto>> getDiscrepancy(
            @PathVariable Long companyId,
            @PathVariable Long discrepancyId,
            Authentication authentication) {

        ReferralBudgetDiscrepancyDto discrepancy = reconciliationService.getDiscrepancy(companyId, discrepancyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy details retrieved", discrepancy));
    }

    @PatchMapping("/discrepancies/{discrepancyId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralBudgetDiscrepancyDto>> updateDiscrepancyStatus(
            @PathVariable Long companyId,
            @PathVariable Long discrepancyId,
            @Valid @RequestBody DiscrepancyInvestigationRequest request,
            Authentication authentication) {

        ReferralBudgetDiscrepancyDto updated = reconciliationService.updateDiscrepancyStatus(companyId, discrepancyId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy status updated successfully", updated));
    }

    @GetMapping("/discrepancies/{discrepancyId}/audit-logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<DiscrepancyAuditLogDto>>> getDiscrepancyAuditLogs(
            @PathVariable Long companyId,
            @PathVariable Long discrepancyId,
            Authentication authentication) {

        List<DiscrepancyAuditLogDto> logs = reconciliationService.getDiscrepancyAuditLogs(companyId, discrepancyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy audit logs retrieved", logs));
    }

    @GetMapping("/reconciliation-summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<ReconciliationSummaryDto>> getReconciliationSummary(
            @PathVariable Long companyId,
            Authentication authentication) {

        ReconciliationSummaryDto summary = reconciliationService.getReconciliationSummary(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation executive summary retrieved", summary));
    }
}

