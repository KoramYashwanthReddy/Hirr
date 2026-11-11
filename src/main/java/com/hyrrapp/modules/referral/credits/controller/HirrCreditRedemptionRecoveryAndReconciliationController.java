package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRedemptionRecoveryAndReconciliationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST Controller for Module 70 — Credit Redemption Failure Recovery,
 * Idempotency & Reconciliation (`/api/v1/credit-redemption-recovery`).
 */
@RestController
@RequestMapping("/api/v1/credit-redemption-recovery")
@RequiredArgsConstructor
public class HirrCreditRedemptionRecoveryAndReconciliationController {

    private final HirrCreditRedemptionRecoveryAndReconciliationService recoveryAndReconciliationService;

    /**
     * Inspects and synchronizes the authoritative recovery status of a redemption operation
     * across Modules 66–69 by its operation reference (CSRED-*, CARED-*, RCROP-*, RFCRED-*).
     */
    @GetMapping("/operations/{operationReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditRedemptionRecoveryCaseDto>> getOrSynchronizeOperationStatus(
            @PathVariable("operationReference") String operationReference,
            Authentication authentication
    ) {
        CreditRedemptionRecoveryCaseDto dto = recoveryAndReconciliationService
                .getOrSynchronizeRecoveryCase(operationReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Redemption operation recovery state retrieved", dto));
    }

    /**
     * Retrieves a specific recovery case by its case reference (CREC-*).
     */
    @GetMapping("/cases/{caseReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditRedemptionRecoveryCaseDto>> getRecoveryCaseByReference(
            @PathVariable("caseReference") String caseReference,
            Authentication authentication
    ) {
        CreditRedemptionRecoveryCaseDto dto = recoveryAndReconciliationService
                .getRecoveryCaseByReference(caseReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recovery case retrieved", dto));
    }

    /**
     * Safely retries or recovers an incomplete redemption operation across Modules 66–69.
     */
    @PostMapping("/operations/{operationReference}/recover")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditRedemptionRecoveryCaseDto>> recoverOperation(
            @PathVariable("operationReference") String operationReference,
            Authentication authentication
    ) {
        CreditRedemptionRecoveryCaseDto dto = recoveryAndReconciliationService
                .recoverRedemptionOperation(operationReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Redemption recovery processed", dto));
    }

    /**
     * Lists paginated recovery cases for an authorized company, user, or administrator.
     */
    @GetMapping("/cases")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CreditRedemptionRecoveryCaseDto>>> listRecoveryCases(
            @RequestParam(name = "companyId", required = false) Long companyId,
            @RequestParam(name = "state", required = false) CreditRedemptionRecoveryState state,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            Authentication authentication
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<CreditRedemptionRecoveryCaseDto> result = recoveryAndReconciliationService
                .listRecoveryCases(companyId, state, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Recovery cases retrieved", result));
    }

    /**
     * Processes a bounded batch of due recovery cases (platform administrator only).
     */
    @PostMapping("/cases/process-batch")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'PLATFORM_ADMIN', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> processDueRecoveryBatch(
            @RequestParam(name = "batchSize", defaultValue = "50") Integer batchSize,
            Authentication authentication
    ) {
        int processed = recoveryAndReconciliationService.processDueRecoveryCasesBatch(batchSize, authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Processed due recovery cases batch",
                Map.of("processedCount", processed)
        ));
    }

    /**
     * Executes an on-demand cross-system credit reconciliation run.
     */
    @PostMapping("/reconciliation/runs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditReconciliationRunResultDto>> executeReconciliationRun(
            @RequestBody(required = false) ExecuteCreditReconciliationRequest request,
            Authentication authentication
    ) {
        CreditReconciliationRunResultDto result = recoveryAndReconciliationService
                .executeReconciliationRun(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit reconciliation run completed", result));
    }

    /**
     * Retrieves a specific reconciliation run and its findings by run reference.
     */
    @GetMapping("/reconciliation/runs/{runReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditReconciliationRunResultDto>> getReconciliationRun(
            @PathVariable("runReference") String runReference,
            Authentication authentication
    ) {
        CreditReconciliationRunResultDto result = recoveryAndReconciliationService
                .getReconciliationRun(runReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run retrieved", result));
    }

    /**
     * Lists paginated reconciliation runs.
     */
    @GetMapping("/reconciliation/runs")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CreditReconciliationRunResultDto>>> listReconciliationRuns(
            @RequestParam(name = "companyId", required = false) Long companyId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            Authentication authentication
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<CreditReconciliationRunResultDto> result = recoveryAndReconciliationService
                .listReconciliationRuns(companyId, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved", result));
    }

    /**
     * Lists paginated reconciliation findings.
     */
    @GetMapping("/reconciliation/findings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CreditReconciliationFindingDto>>> listReconciliationFindings(
            @RequestParam(name = "companyId", required = false) Long companyId,
            @RequestParam(name = "category", required = false) CreditReconciliationCategory category,
            @RequestParam(name = "status", required = false) CreditReconciliationFindingStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            Authentication authentication
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<CreditReconciliationFindingDto> result = recoveryAndReconciliationService
                .listReconciliationFindings(companyId, category, status, pageable, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation findings retrieved", result));
    }

    /**
     * Resolves an open or manual-review reconciliation finding (platform administrator only).
     */
    @PostMapping("/reconciliation/findings/{findingReference}/resolve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'PLATFORM_ADMIN', 'FINANCE_ADMIN')")
    public ResponseEntity<ApiResponse<CreditReconciliationFindingDto>> resolveFinding(
            @PathVariable("findingReference") String findingReference,
            @RequestBody ResolveCreditReconciliationFindingRequest request,
            Authentication authentication
    ) {
        CreditReconciliationFindingDto result = recoveryAndReconciliationService
                .resolveReconciliationFinding(findingReference, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation finding resolved", result));
    }

    /**
     * Retrieves operational observability metrics for credit redemption recovery and reconciliation.
     */
    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CreditRecoveryOperationalSummaryDto>> getOperationalSummary(
            @RequestParam(name = "companyId", required = false) Long companyId,
            Authentication authentication
    ) {
        CreditRecoveryOperationalSummaryDto summary = recoveryAndReconciliationService
                .getOperationalSummary(companyId, authentication);
        return ResponseEntity.ok(ApiResponse.success("Credit recovery operational summary retrieved", summary));
    }
}

