package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.superadmin.*;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.service.SuperAdminSubscriptionOperationsService;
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

/**
 * Super Admin Subscription Operations Console REST Controller.
 * Restricts operational read investigation and state-changing actions strictly to SUPER_ADMIN and ADMIN roles.
 */
@Slf4j
@RestController
@RequestMapping({"/api/super-admin/billing/operations", "/api/v1/system-roles/billing/operations", "/api/system-admin/billing/operations"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminSubscriptionOperationsController {

    private final SuperAdminSubscriptionOperationsService operationsService;

    // 1. Overview Dashboard
    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<SuperAdminOperationsOverviewDto>> getOperationsOverview() {
        SuperAdminOperationsOverviewDto overview = operationsService.getOperationsOverview();
        return ResponseEntity.ok(ApiResponse.success("Super admin operations overview retrieved successfully", overview));
    }

    // 2. Subscriptions
    @GetMapping("/subscriptions")
    public ResponseEntity<ApiResponse<Page<SuperAdminSubscriptionSummaryDto>>> searchSubscriptions(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String planCode,
            @RequestParam(required = false) String subscriberType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SuperAdminSubscriptionSummaryDto> result = operationsService.searchSubscriptions(search, status, planCode, subscriberType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Subscriptions retrieved successfully", result));
    }

    @GetMapping("/subscriptions/{id}")
    public ResponseEntity<ApiResponse<SuperAdminSubscriptionDetailDto>> getSubscriptionDetail(
            @PathVariable Long id
    ) {
        SuperAdminSubscriptionDetailDto detail = operationsService.getSubscriptionDetail(id);
        return ResponseEntity.ok(ApiResponse.success("Subscription detail retrieved successfully", detail));
    }

    // 3. Payment Transactions Explorer
    @GetMapping("/payments")
    public ResponseEntity<ApiResponse<Page<SuperAdminPaymentTransactionDto>>> searchPayments(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) Long subscriptionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SuperAdminPaymentTransactionDto> result = operationsService.searchPaymentTransactions(search, status, provider, subscriptionId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Payment transactions retrieved successfully", result));
    }

    // 4. Recovery (Dunning) Cases
    @GetMapping("/recovery-cases")
    public ResponseEntity<ApiResponse<Page<SuperAdminRecoveryCaseDto>>> searchRecoveryCases(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SuperAdminRecoveryCaseDto> result = operationsService.searchRecoveryCases(search, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Recovery cases retrieved successfully", result));
    }

    // 5. Refunds & Reversals
    @GetMapping("/refunds")
    public ResponseEntity<ApiResponse<Page<RefundEntity>>> searchRefunds(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<RefundEntity> result = operationsService.searchRefunds(search, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Refunds retrieved successfully", result));
    }

    // 6. Invoices
    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<Page<InvoiceEntity>>> searchInvoices(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<InvoiceEntity> result = operationsService.searchInvoices(search, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Invoices retrieved successfully", result));
    }

    // 7. Reconciliation Discrepancies
    @GetMapping("/reconciliation")
    public ResponseEntity<ApiResponse<Page<SuperAdminReconciliationDto>>> searchReconciliation(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SuperAdminReconciliationDto> result = operationsService.searchReconciliationLogs(search, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Reconciliation logs retrieved successfully", result));
    }

    // 8. Webhook Events
    @GetMapping("/webhooks")
    public ResponseEntity<ApiResponse<Page<SuperAdminWebhookEventDto>>> searchWebhooks(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String provider,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SuperAdminWebhookEventDto> result = operationsService.searchWebhookEvents(search, status, provider, pageable);
        return ResponseEntity.ok(ApiResponse.success("Webhook events retrieved successfully", result));
    }

    // 9. Background Jobs
    @GetMapping("/background-jobs")
    public ResponseEntity<ApiResponse<Page<SuperAdminBackgroundJobDto>>> searchBackgroundJobs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<SuperAdminBackgroundJobDto> result = operationsService.searchBackgroundJobs(search, status, jobType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Background jobs retrieved successfully", result));
    }

    // 10. Sensitive Administrative Actions
    @PostMapping("/actions")
    public ResponseEntity<ApiResponse<SuperAdminAdminActionResultDto>> executeAdminAction(
            @Valid @RequestBody SuperAdminAdminActionRequest request,
            Authentication auth
    ) {
        SuperAdminAdminActionResultDto result = operationsService.executeAdminAction(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Administrative action executed successfully", result));
    }
}
