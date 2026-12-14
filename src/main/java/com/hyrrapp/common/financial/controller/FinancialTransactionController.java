package com.hyrrapp.common.financial.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.financial.dto.*;
import com.hyrrapp.common.financial.service.FinancialTransactionService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/financial")
@RequiredArgsConstructor
public class FinancialTransactionController {

    private final FinancialTransactionService financialService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<FinancialCatalogDto>> getCatalog() {
        FinancialCatalogDto catalog = financialService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Financial catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<FinancialSummaryDto>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialSummaryDto summary = financialService.getSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Financial summary retrieved successfully", summary));
    }

    @GetMapping("/transactions")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<List<FinancialTransactionDto>>> listTransactions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FinancialTransactionDto> list = financialService.listTransactions(status, provider, companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial transactions retrieved successfully", list));
    }

    @GetMapping("/transactions/{ref}")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<FinancialTransactionDto>> getTransaction(
            @PathVariable String ref,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialTransactionDto dto = financialService.getTransaction(ref, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial transaction retrieved successfully", dto));
    }

    @PostMapping("/transactions/initiate")
    @PreAuthorize("@supportSecurityEvaluator.canManageFinancialTransactions()")
    public ResponseEntity<ApiResponse<FinancialTransactionDto>> initiatePayment(
            @Valid @RequestBody InitiatePaymentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialTransactionDto dto = financialService.initiatePayment(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial payment initiated successfully", dto));
    }

    @PostMapping("/transactions/{ref}/status")
    @PreAuthorize("@supportSecurityEvaluator.canManageFinancialTransactions()")
    public ResponseEntity<ApiResponse<FinancialTransactionDto>> updateTransactionStatus(
            @PathVariable String ref,
            @Valid @RequestBody UpdateTransactionStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialTransactionDto dto = financialService.updateTransactionStatus(ref, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial transaction status updated successfully", dto));
    }

    @PostMapping("/webhooks/process")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN') and !hasAnyRole('AUDIT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> processWebhook(
            @Valid @RequestBody ProcessWebhookRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Map<String, Object> result = financialService.processWebhookEvent(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Webhook processed successfully", result));
    }

    @PostMapping("/transactions/{ref}/refunds/request")
    @PreAuthorize("@supportSecurityEvaluator.canManageFinancialTransactions()")
    public ResponseEntity<ApiResponse<FinancialRefundOperationDto>> requestRefund(
            @PathVariable String ref,
            @Valid @RequestBody RequestRefundRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialRefundOperationDto dto = financialService.requestRefund(ref, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Refund requested successfully", dto));
    }

    @PostMapping("/transactions/{ref}/refunds/{refundRef}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveRefunds()")
    public ResponseEntity<ApiResponse<FinancialRefundOperationDto>> approveRefund(
            @PathVariable String ref,
            @PathVariable String refundRef,
            @RequestBody(required = false) ApproveRefundRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialRefundOperationDto dto = financialService.approveRefund(ref, refundRef, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Refund approved successfully", dto));
    }

    @GetMapping("/transactions/{ref}/refunds")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<List<FinancialRefundOperationDto>>> getRefunds(
            @PathVariable String ref,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FinancialRefundOperationDto> list = financialService.getRefunds(ref, principal);
        return ResponseEntity.ok(ApiResponse.success("Refund operations retrieved successfully", list));
    }

    @PostMapping("/transactions/{ref}/adjustments")
    @PreAuthorize("@supportSecurityEvaluator.canManageFinancialTransactions()")
    public ResponseEntity<ApiResponse<FinancialAdjustmentDto>> createAdjustment(
            @PathVariable String ref,
            @Valid @RequestBody CreateFinancialAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialAdjustmentDto dto = financialService.createAdjustment(ref, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial adjustment created successfully", dto));
    }

    @GetMapping("/transactions/{ref}/adjustments")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<List<FinancialAdjustmentDto>>> getAdjustments(
            @PathVariable String ref,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FinancialAdjustmentDto> list = financialService.getAdjustments(ref, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial adjustments retrieved successfully", list));
    }

    @PostMapping("/reconciliation/runs")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteFinancialReconciliation()")
    public ResponseEntity<ApiResponse<FinancialReconciliationRunDto>> triggerReconciliation(
            @RequestBody(required = false) TriggerReconciliationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (request == null) {
            request = new TriggerReconciliationRequest();
        }
        FinancialReconciliationRunDto dto = financialService.triggerReconciliation(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation run completed successfully", dto));
    }

    @GetMapping("/reconciliation/runs")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<List<FinancialReconciliationRunDto>>> getReconciliationRuns(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FinancialReconciliationRunDto> list = financialService.getReconciliationRuns(principal);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation runs retrieved successfully", list));
    }

    @GetMapping("/reconciliation/runs/{runRef}/records")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<List<FinancialReconciliationRecordDto>>> getReconciliationRecords(
            @PathVariable String runRef,
            @RequestParam(required = false) String outcome,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FinancialReconciliationRecordDto> list = financialService.getReconciliationRecords(runRef, outcome, principal);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation records retrieved successfully", list));
    }

    @PostMapping("/reconciliation/records/{recordId}/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteFinancialReconciliation()")
    public ResponseEntity<ApiResponse<FinancialReconciliationRecordDto>> resolveDiscrepancy(
            @PathVariable String recordId,
            @Valid @RequestBody ResolveDiscrepancyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        FinancialReconciliationRecordDto dto = financialService.resolveDiscrepancy(recordId, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Discrepancy resolved successfully", dto));
    }

    @GetMapping("/transactions/{ref}/audit-ledger")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<List<FinancialAuditLedgerDto>>> getAuditLedger(
            @PathVariable String ref,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<FinancialAuditLedgerDto> list = financialService.getAuditLedger(ref, principal);
        return ResponseEntity.ok(ApiResponse.success("Financial audit ledger retrieved successfully", list));
    }

    @GetMapping("/reconciliation/runs/{runRef}/report")
    @PreAuthorize("@supportSecurityEvaluator.canViewFinancialDashboard()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> generateReconciliationReport(
            @PathVariable String runRef,
            @AuthenticationPrincipal UserPrincipal principal) {
        Map<String, Object> report = financialService.generateReconciliationReport(runRef, principal);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation audit report generated successfully", report));
    }
}
