package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.service.SuperAdminBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.CouponStatus;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping({"/api/super-admin/billing", "/api/admin/billing", "/api/app/admin/billing", "/api/v1/system-roles/billing", "/api/system-admin/billing"})
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminBillingController {

    private final SuperAdminBillingService billingService;
    private final com.hyrrapp.modules.billing.service.EntitlementService entitlementService;
    private final com.hyrrapp.modules.billing.service.BillingNotificationService billingNotificationService;
    private final com.hyrrapp.modules.billing.service.BillingAnalyticsService billingAnalyticsService;
    private final com.hyrrapp.modules.billing.service.BillingSecurityAuditService securityAuditService;
    private final com.hyrrapp.modules.billing.service.SubscriptionArchitectureService architectureService;
    private final com.hyrrapp.modules.billing.service.SubscriptionLifecycleService lifecycleService;
    private final com.hyrrapp.modules.billing.service.PlanCatalogService planCatalogService;
    private final com.hyrrapp.modules.billing.service.PricingEngineService pricingEngineService;
    private final com.hyrrapp.modules.billing.service.BillingAccountService billingAccountService;
    private final com.hyrrapp.modules.billing.service.SubscriptionScheduleService scheduleService;
    private final com.hyrrapp.modules.billing.service.SubscriptionTrialService trialService;
    private final com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService planChangeService;
    private final com.hyrrapp.modules.billing.service.CouponService couponService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.invoice.service.InvoiceOrchestrationService invoiceOrchestrationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.audit.AuditIntegrityService auditIntegrityService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.audit.BillingAuditTrailService billingAuditTrailService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.monitoring.FinancialMonitoringService financialMonitoringService;

    @GetMapping("/monitoring/metrics")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.monitoring.dto.FinancialMonitoringDashboardDto>> getMonitoringMetrics() {
        if (financialMonitoringService == null) {
            return ResponseEntity.ok(ApiResponse.success("Monitoring service initialized", new com.hyrrapp.modules.billing.monitoring.dto.FinancialMonitoringDashboardDto()));
        }
        return ResponseEntity.ok(ApiResponse.success("Financial monitoring metrics retrieved", financialMonitoringService.getFinancialMonitoringDashboard()));
    }

    // 0. Architecture & Reconciliation Status (Module 01)
    @GetMapping("/architecture-status")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.SubscriptionArchitectureStatusDto>> getArchitectureStatus() {
        return ResponseEntity.ok(ApiResponse.success("Subscription architecture status retrieved", architectureService.getArchitectureStatus()));
    }

    // 1. Overview Dashboard
    @GetMapping({"/overview", "/stats"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBillingOverview() {
        return ResponseEntity.ok(ApiResponse.success("Overview retrieved", billingService.getOverviewData()));
    }

    @GetMapping("/active-subscription")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getActiveSubscription() {
        return ResponseEntity.ok(ApiResponse.success("Active subscription retrieved", billingService.getActiveSubscriptionOverview()));
    }

    // 2. Subscription Plans
    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<SubscriptionPlanEntity>>> getSubscriptionPlans() {
        return ResponseEntity.ok(ApiResponse.success("Plans retrieved", billingService.getAllPlans()));
    }

    @PostMapping("/plans")
    public ResponseEntity<ApiResponse<SubscriptionPlanEntity>> createSubscriptionPlan(
            @RequestBody Map<String, Object> request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Plan created successfully", billingService.createPlan(request, actor)));
    }

    @DeleteMapping("/plans/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSubscriptionPlan(
            @PathVariable String id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        billingService.deletePlanPermanently(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Subscription plan permanently deleted successfully", null));
    }

    @PatchMapping("/plans/{id}/status")
    public ResponseEntity<ApiResponse<SubscriptionPlanEntity>> updatePlanStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String status = body.getOrDefault("status", "ACTIVE");
        return ResponseEntity.ok(ApiResponse.success("Plan status updated", billingService.updatePlanStatus(id, status, actor)));
    }

    // 2.1 Plan Versioning & Catalog Management (Module 04)
    @GetMapping("/plans/catalog")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.PlanDefinitionDto>>> getPlanCatalogWithVersions() {
        return ResponseEntity.ok(ApiResponse.success("Plan catalog with versioning tree retrieved", planCatalogService.getAllPlans(true)));
    }

    @GetMapping("/plans/{id}/definition")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanDefinitionDto>> getPlanDefinition(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Plan definition retrieved", planCatalogService.getPlan(id)));
    }

    @GetMapping("/plans/{id}/versions")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.PlanVersionDto>>> getPlanVersions(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Plan versions retrieved", planCatalogService.getPlanVersions(id)));
    }

    @GetMapping("/plans/versions/{versionId}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> getPlanVersion(@PathVariable Long versionId) {
        return ResponseEntity.ok(ApiResponse.success("Plan version retrieved", planCatalogService.getPlanVersion(versionId)));
    }

    @PostMapping("/plans/{id}/versions")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> createDraftPlanVersion(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.billing.dto.CreatePlanVersionRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Draft plan version created", planCatalogService.createDraftVersion(id, request, actor)));
    }

    @PostMapping("/plans/versions/{versionId}/clone")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> clonePlanVersion(
            @PathVariable Long versionId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String summary = body != null ? body.get("changeSummary") : "Cloned from version " + versionId;
        return ResponseEntity.ok(ApiResponse.success("Plan version cloned into new draft", planCatalogService.cloneVersionAsDraft(versionId, summary, actor)));
    }

    @PutMapping("/plans/versions/{versionId}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> updateDraftPlanVersion(
            @PathVariable Long versionId,
            @RequestBody com.hyrrapp.modules.billing.dto.UpdatePlanVersionRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Draft plan version updated", planCatalogService.updateDraftVersion(versionId, request, actor)));
    }

    @PostMapping("/plans/versions/{versionId}/publish")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> publishPlanVersion(
            @PathVariable Long versionId,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Plan version published successfully", planCatalogService.publishVersion(versionId, actor)));
    }

    @PostMapping("/plans/versions/{versionId}/retire")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> retirePlanVersion(
            @PathVariable Long versionId,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Plan version retired", planCatalogService.retireVersion(versionId, actor)));
    }

    @PostMapping("/plans/versions/{versionId}/archive")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanVersionDto>> archivePlanVersion(
            @PathVariable Long versionId,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Plan version archived", planCatalogService.archiveVersion(versionId, actor)));
    }

    // 2.2 Advanced Pricing & Price History (Module 05)
    @GetMapping("/plans/{id}/prices/history")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.PriceHistoryDto>>> getPlanPriceHistory(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Plan price history retrieved", pricingEngineService.getPriceHistory(id)));
    }

    @GetMapping("/plans/{id}/prices/resolve")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.domain.model.PlanPriceSnapshot>> resolvePlanPrice(
            @PathVariable Long id,
            @RequestParam(required = false) String effectiveAt,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) String interval) {
        java.time.LocalDateTime evalTime = (effectiveAt != null && !effectiveAt.isBlank())
                ? java.time.LocalDateTime.parse(effectiveAt)
                : java.time.LocalDateTime.now();
        com.hyrrapp.modules.billing.entity.BillingInterval billingInterval = (interval != null && !interval.isBlank())
                ? com.hyrrapp.modules.billing.entity.BillingInterval.valueOf(interval.trim().toUpperCase())
                : null;
        return ResponseEntity.ok(ApiResponse.success("Authoritative plan price resolved",
                pricingEngineService.resolvePrice(id, evalTime, currency, billingInterval)));
    }

    @PostMapping("/plans/{id}/prices/change")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PriceHistoryDto>> submitPriceChange(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.billing.dto.PriceChangeRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Price change submitted successfully",
                pricingEngineService.recordPriceChange(id, request, actor)));
    }

    @PostMapping("/plans/prices/{priceId}/cancel")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PriceHistoryDto>> cancelScheduledPrice(
            @PathVariable Long priceId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = body != null ? body.get("reason") : "Scheduled price change cancelled by administrative action";
        return ResponseEntity.ok(ApiResponse.success("Scheduled price change cancelled",
                pricingEngineService.cancelScheduledPriceChange(priceId, reason, actor)));
    }

    // 2.3 Multi-Tenant Billing Accounts & Customer Ownership (Module 06)
    @GetMapping("/accounts")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.BillingAccountDto>>> getBillingAccounts(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search) {
        com.hyrrapp.modules.billing.entity.BillingAccountType accountType = (type != null && !type.isBlank())
                ? com.hyrrapp.modules.billing.entity.BillingAccountType.valueOf(type.trim().toUpperCase())
                : null;
        com.hyrrapp.modules.billing.entity.BillingAccountStatus accountStatus = (status != null && !status.isBlank())
                ? com.hyrrapp.modules.billing.entity.BillingAccountStatus.valueOf(status.trim().toUpperCase())
                : null;
        return ResponseEntity.ok(ApiResponse.success("Billing accounts retrieved",
                billingAccountService.getAllBillingAccounts(accountType, accountStatus, search)));
    }

    @GetMapping("/accounts/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.BillingAccountDto>> getBillingAccountById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Billing account details retrieved",
                billingAccountService.getBillingAccountById(id)));
    }

    @PostMapping("/accounts/reconcile")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.ReconciliationReportDto>> reconcileBillingOwnership(Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Legacy billing ownership reconciliation executed",
                billingAccountService.reconcileLegacyOwnership(actor)));
    }

    // 2.4 Flexible Billing Intervals & Subscription Schedules (Module 07)
    @GetMapping("/schedules/due")
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<com.hyrrapp.modules.billing.dto.SubscriptionScheduleDto>>> getDueRenewals(
            @RequestParam(required = false) String cutoff,
            org.springframework.data.domain.Pageable pageable) {
        java.time.LocalDateTime cutoffTime = (cutoff != null && !cutoff.isBlank())
                ? java.time.LocalDateTime.parse(cutoff)
                : java.time.LocalDateTime.now();
        return ResponseEntity.ok(ApiResponse.success("Due renewals retrieved",
                scheduleService.findDueRenewals(cutoffTime, pageable)));
    }

    @GetMapping("/subscriptions/{id}/schedule")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.SubscriptionScheduleDto>> getAdminSubscriptionSchedule(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Subscription schedule retrieved",
                scheduleService.getSubscriptionSchedule(id)));
    }

    // 2.5 Subscription Trials, Eligibility & Expiration Engine (Module 08)
    @PostMapping("/trials/process-expirations")
    public ResponseEntity<ApiResponse<Map<String, Object>>> processTrialExpirations(Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        int expiredCount = trialService.processExpiredTrials();
        return ResponseEntity.ok(ApiResponse.success("Trial expirations processed successfully", Map.of(
                "expiredCount", expiredCount,
                "executedBy", actor,
                "timestamp", java.time.LocalDateTime.now()
        )));
    }

    // 3. Add-on Products
    @GetMapping("/addons")
    public ResponseEntity<ApiResponse<List<AddonProductEntity>>> getAddons() {
        return ResponseEntity.ok(ApiResponse.success("Add-ons retrieved", billingService.getAllAddons()));
    }

    @PostMapping("/addons")
    public ResponseEntity<ApiResponse<AddonProductEntity>> createAddon(
            @RequestBody Map<String, Object> request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Add-on created successfully", billingService.createAddon(request, actor)));
    }

    // 4. Subscriptions
    @GetMapping({"/subscriptions", "/subscriptions/all"})
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getAllSubscriptions() {
        List<SubscriptionEntity> all = new ArrayList<>();
        all.addAll(billingService.getCompanySubscriptions());
        all.addAll(billingService.getIndividualSubscriptions());
        return ResponseEntity.ok(ApiResponse.success("All subscriptions retrieved", all));
    }

    @GetMapping("/subscriptions/company")
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getCompanySubscriptions() {
        return ResponseEntity.ok(ApiResponse.success("Company subscriptions retrieved", billingService.getCompanySubscriptions()));
    }

    @GetMapping("/subscriptions/individual")
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getIndividualSubscriptions() {
        return ResponseEntity.ok(ApiResponse.success("Individual user subscriptions retrieved", billingService.getIndividualSubscriptions()));
    }

    @GetMapping("/subscriptions/{id}/lifecycle-status")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.SubscriptionLifecycleStatusDto>> getSubscriptionLifecycleStatus(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Subscription lifecycle status retrieved", lifecycleService.getLifecycleStatus(id)));
    }

    @PostMapping("/subscriptions/{id}/cancel")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> cancelSubscription(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = (body != null && body.containsKey("reason")) ? String.valueOf(body.get("reason")) : "Administrative cancellation";
        boolean immediate = (body == null || !body.containsKey("immediate")) || Boolean.parseBoolean(String.valueOf(body.get("immediate")));
        return ResponseEntity.ok(ApiResponse.success("Subscription canceled", lifecycleService.cancel(id, reason, immediate, actor)));
    }

    @PostMapping("/subscriptions/{id}/revoke-cancellation")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> revokeCancellation(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Scheduled cancellation revoked", lifecycleService.revokeCancellation(id, actor)));
    }

    @PostMapping("/subscriptions/{id}/suspend")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> suspendSubscription(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = (body != null) ? body.getOrDefault("reason", "Administrative hold") : "Administrative hold";
        return ResponseEntity.ok(ApiResponse.success("Subscription suspended", lifecycleService.suspend(id, reason, actor)));
    }

    @PostMapping("/subscriptions/{id}/unsuspend")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> unsuspendSubscription(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Subscription suspension lifted", lifecycleService.unsuspend(id, actor)));
    }

    // 5. Transactions & Payment Provider
    @GetMapping("/transactions/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTransactionStats() {
        return ResponseEntity.ok(ApiResponse.success("Transaction stats retrieved", billingService.getTransactionStats()));
    }

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<PaymentTransactionEntity>>> getTransactions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String customerType,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) String search) {
        if (status == null && customerType == null && provider == null && search == null) {
            return ResponseEntity.ok(ApiResponse.success("Transactions retrieved", billingService.getAllTransactions()));
        }
        return ResponseEntity.ok(ApiResponse.success("Filtered transactions retrieved", 
                billingService.getFilteredTransactions(status, customerType, provider, search)));
    }

    @GetMapping("/transactions/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTransactionDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Transaction details retrieved", billingService.getTransactionDetail(id)));
    }

    @PostMapping("/transactions/{id}/refund")
    public ResponseEntity<ApiResponse<RefundEntity>> processTransactionRefund(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = body.getOrDefault("reason", "Customer requested refund").toString();
        BigDecimal amount = body.get("amount") != null ? new BigDecimal(body.get("amount").toString()) : null;
        return ResponseEntity.ok(ApiResponse.success("Refund processed successfully", billingService.processRefund(id, amount, reason, actor)));
    }

    @PostMapping("/payment-providers/razorpay/create-order")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createRazorpayOrder(
            @RequestBody Map<String, Object> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        Long planId = Long.parseLong(body.get("planId").toString());
        Long customerId = Long.parseLong(body.getOrDefault("customerId", "1").toString());
        String customerType = body.getOrDefault("customerType", "COMPANY").toString();
        return ResponseEntity.ok(ApiResponse.success("Order created", billingService.createPaymentOrder(planId, customerId, customerType, actor)));
    }

    @PostMapping("/payment-providers/razorpay/verify-payment")
    public ResponseEntity<ApiResponse<PaymentTransactionEntity>> verifyRazorpayPayment(
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String orderId = body.get("razorpayOrderId");
        String paymentId = body.get("razorpayPaymentId");
        String signature = body.get("razorpaySignature");
        return ResponseEntity.ok(ApiResponse.success("Payment verified", billingService.verifyPayment(orderId, paymentId, signature, actor)));
    }

    @PostMapping("/payment-providers/razorpay/test")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testRazorpayConnection(
            @RequestBody Map<String, String> body) {
        String keyId = body.get("keyId");
        String keySecret = body.get("keySecret");
        return ResponseEntity.ok(ApiResponse.success("Connection test completed", billingService.testRazorpayConnection(keyId, keySecret)));
    }

    // 6. Invoices
    @GetMapping("/invoices/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getInvoiceStats() {
        return ResponseEntity.ok(ApiResponse.success("Invoice stats retrieved", billingService.getInvoiceStats()));
    }

    @GetMapping("/invoices")
    public ResponseEntity<ApiResponse<List<InvoiceEntity>>> getInvoices(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String search) {
        if (status == null && paymentStatus == null && search == null) {
            return ResponseEntity.ok(ApiResponse.success("Invoices retrieved", billingService.getAllInvoices()));
        }
        return ResponseEntity.ok(ApiResponse.success("Filtered invoices retrieved",
                billingService.getFilteredInvoices(status, paymentStatus, search)));
    }

    @GetMapping("/invoices/details/{invoiceNo}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getInvoiceDetail(@PathVariable String invoiceNo) {
        return ResponseEntity.ok(ApiResponse.success("Invoice details retrieved", billingService.getInvoiceDetailByNumber(invoiceNo)));
    }

    @PostMapping("/invoices/{id}/void")
    public ResponseEntity<ApiResponse<InvoiceEntity>> voidInvoice(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = body.getOrDefault("reason", "Administrative void").toString();
        return ResponseEntity.ok(ApiResponse.success("Invoice voided successfully", billingService.voidInvoice(id, reason, actor)));
    }

    @PostMapping("/invoices/{id}/resend")
    public ResponseEntity<ApiResponse<Map<String, Object>>> resendInvoice(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Invoice email dispatched", billingService.resendInvoice(id, actor)));
    }

    @GetMapping("/invoices/{invoiceNo}/download")
    public ResponseEntity<byte[]> downloadInvoice(@PathVariable String invoiceNo) {
        if (invoiceOrchestrationService != null) {
            try {
                var invoice = billingService.getAllInvoices().stream()
                        .filter(i -> invoiceNo.equalsIgnoreCase(i.getInvoiceNumber()))
                        .findFirst()
                        .orElse(null);
                if (invoice != null) {
                    byte[] pdfBytes = invoiceOrchestrationService.getOrGenerateInvoicePdf(invoice.getId());
                    return ResponseEntity.ok()
                            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"Invoice-" + invoiceNo + ".pdf\"")
                            .header(HttpHeaders.CACHE_CONTROL, "must-revalidate, post-check=0, pre-check=0")
                            .contentType(MediaType.APPLICATION_PDF)
                            .contentLength(pdfBytes.length)
                            .body(pdfBytes);
                }
            } catch (Exception ex) {
                // log and fallback
            }
        }

        String content = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n" +
                "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n" +
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n" +
                "4 0 obj\n<< /Length 85 >>\nstream\nBT\n/F1 12 Tf\n50 700 Td\n(HIRRAPP TAX INVOICE - " + invoiceNo + ") '\nET\nendstream\nendobj\n" +
                "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n" +
                "xref\n0 6\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n0000000228 00000 n \n0000000364 00000 n \n" +
                "trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n435\n%%EOF\n";

        byte[] pdfBytes = content.getBytes(StandardCharsets.ISO_8859_1);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"Invoice-" + invoiceNo + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdfBytes.length)
                .body(pdfBytes);
    }

    // 7. Refunds
    @GetMapping("/refunds/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRefundStats() {
        return ResponseEntity.ok(ApiResponse.success("Refund stats retrieved", billingService.getRefundStats()));
    }

    // 8. Billing Settings
    @GetMapping("/settings")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSettings() {
        return ResponseEntity.ok(ApiResponse.success("Billing settings retrieved", billingService.getBillingSettings()));
    }

    @PutMapping("/settings")
    public ResponseEntity<ApiResponse<String>> saveSettings(
            @RequestBody Map<String, String> settings,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        billingService.saveSettings(settings, actor);
        return ResponseEntity.ok(ApiResponse.success("Billing settings saved successfully", "OK"));
    }

    // 9. Audit Logs
    @GetMapping("/audit-logs")
    public ResponseEntity<ApiResponse<List<BillingAuditLogEntity>>> getAuditLogs() {
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved", billingService.getAuditLogs()));
    }

    // 11. Payment Methods & Gateway Management
    @GetMapping("/payment-providers")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getPaymentProvidersConfig() {
        return ResponseEntity.ok(ApiResponse.success("Payment providers retrieved", billingService.getPaymentProvidersConfig()));
    }

    @PutMapping("/payment-providers")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updatePaymentProviderConfig(
            @RequestBody Map<String, Object> config,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Payment provider configuration updated",
                billingService.updatePaymentProviderConfig(config, actor)));
    }

    @GetMapping("/payment-modes")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getPaymentModesConfig() {
        return ResponseEntity.ok(ApiResponse.success("Payment modes retrieved", billingService.getPaymentModesConfig()));
    }

    @PutMapping("/payment-modes")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updatePaymentModesConfig(
            @RequestBody Map<String, Object> modesMap,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Payment modes updated",
                billingService.updatePaymentModesConfig(modesMap, actor)));
    }

    @GetMapping("/payment-providers/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getGatewayHealth() {
        return ResponseEntity.ok(ApiResponse.success("Gateway health status retrieved", billingService.getGatewayHealth()));
    }


    @GetMapping("/currencies")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCurrencyConfig() {
        return ResponseEntity.ok(ApiResponse.success("Currency configuration retrieved", billingService.getCurrencyConfig()));
    }

    @PutMapping("/currencies")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateCurrencyConfig(
            @RequestBody Map<String, String> currencyData,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Currency configuration updated",
                billingService.updateCurrencyConfig(currencyData, actor)));
    }

    // 12. Subscription Renewals & Lifecycle
    @GetMapping("/renewals/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRenewalDashboardStats() {
        return ResponseEntity.ok(ApiResponse.success("Renewal stats retrieved", billingService.getRenewalDashboardStats()));
    }

    @GetMapping("/renewals")
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getRenewals(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String subscriberType,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(ApiResponse.success("Renewals retrieved",
                billingService.getFilteredRenewals(status, subscriberType, search)));
    }

    @PostMapping("/renewals/process-due")
    public ResponseEntity<ApiResponse<Map<String, Object>>> processDueRenewals() {
        return ResponseEntity.ok(ApiResponse.success("Scheduled renewals processed", billingService.processScheduledRenewals()));
    }

    @PostMapping("/renewals/{id}/renew")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> processManualRenewal(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Manual subscription renewal executed", billingService.processSingleRenewal(id, actor)));
    }

    @PostMapping("/renewals/{id}/change-plan")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> changeSubscriptionPlan(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        Long planId = Long.parseLong(body.get("planId").toString());
        boolean immediate = body.get("immediate") == null || Boolean.parseBoolean(body.get("immediate").toString());
        return ResponseEntity.ok(ApiResponse.success("Subscription plan changed", billingService.changeSubscriptionPlan(id, planId, immediate, actor)));
    }

    // 12.1 Subscription Plan Change & Proration (Module 09)
    @PostMapping("/subscriptions/{id}/plan-change/preview")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanChangePreviewDto>> previewAdminPlanChange(
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.billing.dto.PlanChangePreviewRequest request,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.success("Plan change preview generated", planChangeService.previewPlanChange(id, request, auth)));
    }

    @PostMapping("/subscriptions/{id}/plan-change/execute")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanChangeResultDto>> executeAdminPlanChange(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        Long planId = Long.parseLong(body.get("planId").toString());
        boolean immediate = body.get("immediate") == null || Boolean.parseBoolean(body.get("immediate").toString());
        String providerPaymentId = body.get("providerPaymentId") != null ? body.get("providerPaymentId").toString() : null;
        return ResponseEntity.ok(ApiResponse.success("Plan change executed", planChangeService.adminChangePlan(id, planId, immediate, providerPaymentId, actor)));
    }

    @GetMapping("/subscriptions/{id}/plan-change/history")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.PlanChangeResultDto>>> getPlanChangeHistory(
            @PathVariable Long id,
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.success("Plan change history retrieved", planChangeService.listPlanChangeHistory(id, auth)));
    }

    @PostMapping("/subscriptions/{id}/plan-change/apply-scheduled")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.PlanChangeResultDto>> applyScheduledPlanChange(
            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Scheduled plan change applied", planChangeService.applyScheduledPlanChange(id)));
    }

    // 13. Billing Notifications Management
    @GetMapping("/notifications/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getNotificationStats() {
        return ResponseEntity.ok(ApiResponse.success("Notification stats retrieved", billingNotificationService.getBillingNotificationStats()));
    }

    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.email.dto.EmailResponse>>> getNotifications(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String resourceType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(ApiResponse.success("Billing notifications retrieved",
                billingNotificationService.getFilteredBillingNotifications(search, type, status, resourceType, page, size)));
    }

    @GetMapping("/notifications/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.email.dto.EmailResponse>> getNotificationDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Notification detail retrieved", billingNotificationService.getBillingNotificationById(id)));
    }

    @PostMapping("/notifications/{id}/retry")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.email.dto.EmailResponse>> retryNotification(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Notification retry executed", billingNotificationService.retryBillingNotification(id, actor)));
    }

    @PostMapping("/notifications/process-retries")
    public ResponseEntity<ApiResponse<Map<String, Object>>> processNotificationRetries() {
        return ResponseEntity.ok(ApiResponse.success("Notification retries processed", billingNotificationService.processScheduledRetries()));
    }

    // 14. Billing & Financial Analytics (delegated to SuperAdminRevenueAnalyticsController)

    @GetMapping("/quotas")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getTenantQuotas() {
        return ResponseEntity.ok(ApiResponse.success("Tenant quotas retrieved",
                entitlementService.getUsageLimitsOverview()));
    }

    // 15. Security & Audit Management
    @GetMapping("/security/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSecurityStats() {
        return ResponseEntity.ok(ApiResponse.success("Security dashboard stats retrieved",
                securityAuditService.getSecurityDashboardStats()));
    }

    @GetMapping("/security/audit-logs")
    public ResponseEntity<ApiResponse<com.hyrrapp.common.api.PageResponse<com.hyrrapp.modules.billing.entity.BillingAuditLogEntity>>> getFilteredAuditLogs(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(ApiResponse.success("Security audit logs retrieved",
                securityAuditService.getFilteredAuditLogs(search, action, outcome, severity, startDate, endDate, page, size)));
    }

    @GetMapping("/security/audit-logs/{id}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.entity.BillingAuditLogEntity>> getAuditLogDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Audit log details retrieved",
                securityAuditService.getAuditLogById(id)));
    }

    @GetMapping("/security/export")
    public ResponseEntity<byte[]> exportSecurityAuditLogsCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        byte[] csvData = securityAuditService.exportAuditLogsCsv(search, action, outcome, severity, startDate, endDate, actor);
        String filename = "security-audit-report-" + System.currentTimeMillis() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .contentLength(csvData.length)
                .body(csvData);
    }

    @PostMapping("/security/integrity/verify")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationResultDto>> verifyIntegrity(
            @RequestBody(required = false) com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationRequest request,
            Authentication auth) {
        if (auditIntegrityService == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.error("Audit integrity service not available"));
        }
        return ResponseEntity.ok(ApiResponse.success("Audit integrity verification completed",
                auditIntegrityService.verifyIntegrity(request, auth)));
    }

    @GetMapping("/security/integrity/runs")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.audit.AuditIntegrityRunEntity>>> getVerificationRuns() {
        if (auditIntegrityService == null) {
            return ResponseEntity.ok(ApiResponse.success("Integrity service not available", List.of()));
        }
        return ResponseEntity.ok(ApiResponse.success("Integrity verification runs retrieved",
                auditIntegrityService.getRecentVerificationRuns()));
    }

    @GetMapping("/security/resources/{resourceType}/{resourceId}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.audit.dto.AuditResourceTimelineDto>> getResourceTimeline(
            @PathVariable String resourceType,
            @PathVariable String resourceId) {
        if (billingAuditTrailService == null) {
            return ResponseEntity.ok(ApiResponse.success("Audit trail service not available",
                    com.hyrrapp.modules.billing.audit.dto.AuditResourceTimelineDto.builder().targetEntity(resourceType).targetEntityId(resourceId).build()));
        }
        return ResponseEntity.ok(ApiResponse.success("Resource timeline retrieved",
                billingAuditTrailService.getResourceTimeline(resourceType, resourceId)));
    }

    // 16. Coupons, Promotions & Discount Engine (Module 10)
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @GetMapping("/coupons/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCouponStats() {
        return ResponseEntity.ok(ApiResponse.success("Coupon statistics retrieved", couponService.getCouponStats()));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @GetMapping("/coupons")
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<CouponDto>>> listCoupons(
            @RequestParam(required = false) CouponStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success("Coupons retrieved successfully",
                couponService.listCoupons(status, search, pageable)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @PostMapping("/coupons")
    public ResponseEntity<ApiResponse<CouponDto>> createCoupon(
            @Valid @RequestBody CreateCouponRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.success("Coupon created successfully", couponService.createCoupon(request, actor)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @GetMapping("/coupons/{id}")
    public ResponseEntity<ApiResponse<CouponDto>> getCouponById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Coupon details retrieved", couponService.getCouponById(id)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @PutMapping("/coupons/{id}")
    public ResponseEntity<ApiResponse<CouponDto>> updateCoupon(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCouponRequest request,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Coupon updated successfully",
                couponService.updateCoupon(id, request, actor)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @PostMapping("/coupons/{id}/publish")
    public ResponseEntity<ApiResponse<CouponDto>> publishCoupon(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Coupon published successfully",
                couponService.publishCoupon(id, actor)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @PostMapping("/coupons/{id}/disable")
    public ResponseEntity<ApiResponse<CouponDto>> disableCoupon(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        return ResponseEntity.ok(ApiResponse.success("Coupon disabled successfully",
                couponService.disableCoupon(id, actor)));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @DeleteMapping("/coupons/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCoupon(
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        couponService.deleteCoupon(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Coupon deleted successfully", null));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN', 'FINANCE_ADMIN', 'BILLING_ADMIN')")
    @GetMapping("/coupons/{id}/redemptions")
    public ResponseEntity<ApiResponse<List<CouponRedemptionDto>>> listCouponRedemptions(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Coupon redemptions retrieved",
                couponService.listCouponRedemptions(id)));
    }
}

