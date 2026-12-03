package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dto.ledger.*;
import com.hyrrapp.modules.billing.entity.FinancialAdjustmentStatus;
import com.hyrrapp.modules.billing.entity.FinancialLedgerEntryEntity;
import com.hyrrapp.modules.billing.ledger.service.FinancialAdjustmentService;
import com.hyrrapp.modules.billing.ledger.service.FinancialLedgerPostingService;
import com.hyrrapp.modules.billing.ledger.service.FinancialReconciliationService;
import com.hyrrapp.modules.billing.reconciliation.ReconciliationDiscrepancyEntity;
import com.hyrrapp.modules.billing.reconciliation.ReconciliationRepairResultDto;
import com.hyrrapp.modules.billing.repository.FinancialLedgerEntryRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/admin/ledger", "/api/super-admin/billing/ledger"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN')")
public class FinancialLedgerAdminController {

    private final FinancialLedgerPostingService postingService;
    private final FinancialAdjustmentService adjustmentService;
    private final FinancialReconciliationService reconciliationService;
    private final FinancialLedgerEntryRepository ledgerEntryRepository;

    /**
     * List immutable financial ledger entries with pagination and optional billing account filter.
     */
    @GetMapping("/entries")
    public ResponseEntity<ApiResponse<PageResponse<FinancialLedgerEntryResponseDto>>> listEntries(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int sanitizedPage = Math.max(0, page);
        int sanitizedSize = (size > 0 && size <= 100) ? size : 20;
        Pageable pageable = PageRequest.of(sanitizedPage, sanitizedSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<FinancialLedgerEntryEntity> pageResult;
        if (billingAccountId != null) {
            pageResult = ledgerEntryRepository.findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId, pageable);
        } else {
            pageResult = ledgerEntryRepository.findAll(pageable);
        }

        PageResponse<FinancialLedgerEntryResponseDto> response = PageResponse.of(pageResult, FinancialLedgerEntryResponseDto::fromEntity);
        return ResponseEntity.ok(ApiResponse.success("Financial ledger entries retrieved", response));
    }

    /**
     * List financial adjustments with optional status filter.
     */
    @GetMapping("/adjustments")
    public ResponseEntity<ApiResponse<PageResponse<FinancialAdjustmentResponseDto>>> listAdjustments(
            @RequestParam(required = false) FinancialAdjustmentStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageResponse<FinancialAdjustmentResponseDto> response = adjustmentService.listAdjustments(status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Financial adjustments retrieved", response));
    }

    /**
     * Get specific financial adjustment details.
     */
    @GetMapping("/adjustments/{id}")
    public ResponseEntity<ApiResponse<FinancialAdjustmentResponseDto>> getAdjustment(@PathVariable Long id) {
        FinancialAdjustmentResponseDto response = adjustmentService.getAdjustment(id);
        return ResponseEntity.ok(ApiResponse.success("Financial adjustment details retrieved", response));
    }

    /**
     * Submit a financial adjustment request requiring dual-control approval.
     */
    @PostMapping("/adjustments")
    public ResponseEntity<ApiResponse<FinancialAdjustmentResponseDto>> requestAdjustment(
            @Valid @RequestBody FinancialAdjustmentRequestDto request,
            Authentication auth) {
        String actor = (auth != null && auth.getName() != null) ? auth.getName() : "admin@hyrrapp.com";
        FinancialAdjustmentResponseDto response = adjustmentService.requestAdjustment(request, actor);
        return ResponseEntity.ok(ApiResponse.success("Financial adjustment requested successfully", response));
    }

    /**
     * Approve or reject a financial adjustment with segregation of duties enforcement.
     */
    @PostMapping("/adjustments/{id}/approve")
    public ResponseEntity<ApiResponse<FinancialAdjustmentResponseDto>> approveAdjustment(
            @PathVariable Long id,
            @Valid @RequestBody FinancialAdjustmentApprovalDto approval,
            Authentication auth) {
        String actor = (auth != null && auth.getName() != null) ? auth.getName() : "superadmin@hyrrapp.com";
        FinancialAdjustmentResponseDto response = adjustmentService.approveAdjustment(id, approval, actor);
        String msg = Boolean.TRUE.equals(approval.getApproved()) ? "Financial adjustment approved and posted" : "Financial adjustment rejected";
        return ResponseEntity.ok(ApiResponse.success(msg, response));
    }

    /**
     * Reverse a posted financial adjustment via a compensating entry.
     */
    @PostMapping("/adjustments/{id}/reverse")
    public ResponseEntity<ApiResponse<FinancialAdjustmentResponseDto>> reverseAdjustment(
            @PathVariable Long id,
            @RequestParam(defaultValue = "Administrative reversal") String reason,
            Authentication auth) {
        String actor = (auth != null && auth.getName() != null) ? auth.getName() : "superadmin@hyrrapp.com";
        FinancialAdjustmentResponseDto response = adjustmentService.reverseAdjustment(id, reason, actor);
        return ResponseEntity.ok(ApiResponse.success("Financial adjustment reversed successfully", response));
    }

    /**
     * Run a comprehensive financial discrepancy detection scan.
     */
    @PostMapping("/reconciliation/scan")
    public ResponseEntity<ApiResponse<List<ReconciliationDiscrepancyEntity>>> scanDiscrepancies(
            @RequestParam(required = false) Long billingAccountId) {
        List<ReconciliationDiscrepancyEntity> discrepancies = reconciliationService.scanFinancialDiscrepancies(billingAccountId);
        return ResponseEntity.ok(ApiResponse.success("Financial reconciliation scan completed. Found " + discrepancies.size() + " discrepancies", discrepancies));
    }

    /**
     * Execute deterministic automated repair for eligible financial discrepancies.
     */
    @PostMapping("/reconciliation/repair/{discrepancyId}")
    public ResponseEntity<ApiResponse<ReconciliationRepairResultDto>> repairDiscrepancy(
            @PathVariable Long discrepancyId,
            Authentication auth) {
        String actor = (auth != null && auth.getName() != null) ? auth.getName() : "superadmin@hyrrapp.com";
        ReconciliationRepairResultDto result = reconciliationService.repairFinancialDiscrepancy(discrepancyId, actor);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy remediation processed", result));
    }

    /**
     * Retrieve financial ledger and reconciliation operational metrics.
     */
    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<FinancialLedgerMetricsDto>> getMetrics() {
        FinancialLedgerMetricsDto metrics = reconciliationService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Financial ledger metrics retrieved successfully", metrics));
    }
}
