package com.hyrrapp.modules.referral.ledger.reconciliation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.ledger.reconciliation.dto.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyCategory;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancySeverity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationRunStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.service.ReferralLedgerReconciliationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/referral-ledger-reconciliation")
@RequiredArgsConstructor
public class ReferralLedgerReconciliationController {

    private final ReferralLedgerReconciliationService reconciliationService;

    @PostMapping("/runs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerReconciliationRunDto>> initiateReconciliation(
            @Valid @RequestBody InitiateLedgerReconciliationRequest request,
            Authentication authentication
    ) {
        LedgerReconciliationRunDto result = reconciliationService.initiateReconciliation(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Ledger reconciliation completed successfully", result));
    }

    @GetMapping("/runs/{runReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerReconciliationRunDto>> getRunByReference(
            @PathVariable String runReference,
            Authentication authentication
    ) {
        LedgerReconciliationRunDto result = reconciliationService.getRunByReference(runReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run retrieved successfully", result));
    }

    @GetMapping("/runs")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<Page<LedgerReconciliationRunDto>>> searchRuns(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) LedgerReconciliationRunStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        Page<LedgerReconciliationRunDto> results = reconciliationService.searchRuns(companyId, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved successfully", results));
    }

    @GetMapping("/discrepancies/{discrepancyReference}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerDiscrepancyDto>> getDiscrepancyByReference(
            @PathVariable String discrepancyReference,
            Authentication authentication
    ) {
        LedgerDiscrepancyDto result = reconciliationService.getDiscrepancyByReference(discrepancyReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy retrieved successfully", result));
    }

    @GetMapping("/discrepancies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<Page<LedgerDiscrepancyDto>>> searchDiscrepancies(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) LedgerDiscrepancyCategory category,
            @RequestParam(required = false) LedgerDiscrepancyStatus status,
            @RequestParam(required = false) LedgerDiscrepancySeverity severity,
            Pageable pageable,
            Authentication authentication
    ) {
        Page<LedgerDiscrepancyDto> results = reconciliationService.searchDiscrepancies(
                companyId, category, status, severity, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancies retrieved successfully", results));
    }

    @PutMapping("/discrepancies/{discrepancyReference}/investigate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerDiscrepancyDto>> investigateDiscrepancy(
            @PathVariable String discrepancyReference,
            @Valid @RequestBody InvestigateDiscrepancyRequest request,
            Authentication authentication
    ) {
        LedgerDiscrepancyDto result = reconciliationService.investigateDiscrepancy(discrepancyReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy investigation updated successfully", result));
    }

    @PostMapping("/discrepancies/{discrepancyReference}/verify-resolution")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<LedgerDiscrepancyDto>> verifyAndResolveDiscrepancy(
            @PathVariable String discrepancyReference,
            @RequestBody(required = false) VerifyResolutionRequest request,
            Authentication authentication
    ) {
        LedgerDiscrepancyDto result = reconciliationService.verifyAndResolveDiscrepancy(discrepancyReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy resolution verified successfully", result));
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<TrialBalanceReportDto>> generateTrialBalance(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false, defaultValue = "USD") String currency,
            Authentication authentication
    ) {
        TrialBalanceReportDto report = reconciliationService.generateTrialBalance(companyId, currency, authentication);
        return ResponseEntity.ok(ApiResponse.success("Trial balance generated successfully", report));
    }
}

