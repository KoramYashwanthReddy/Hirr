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

import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/super-admin/billing")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminBillingController {

    private final SuperAdminBillingService billingService;
    private final com.hyrrapp.modules.billing.service.EntitlementService entitlementService;
    private final com.hyrrapp.modules.billing.service.BillingNotificationService billingNotificationService;
    private final com.hyrrapp.modules.billing.service.BillingAnalyticsService billingAnalyticsService;
    private final com.hyrrapp.modules.billing.service.BillingSecurityAuditService securityAuditService;

    // 1. Overview Dashboard
    @GetMapping("/overview")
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
            @PathVariable Long id,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        billingService.deletePlan(id, actor);
        return ResponseEntity.ok(ApiResponse.success("Plan deleted successfully", null));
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
    @GetMapping("/subscriptions/company")
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getCompanySubscriptions() {
        return ResponseEntity.ok(ApiResponse.success("Company subscriptions retrieved", billingService.getCompanySubscriptions()));
    }

    @GetMapping("/subscriptions/individual")
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getIndividualSubscriptions() {
        return ResponseEntity.ok(ApiResponse.success("Individual user subscriptions retrieved", billingService.getIndividualSubscriptions()));
    }

    @PostMapping("/subscriptions/{id}/cancel")
    public ResponseEntity<ApiResponse<SubscriptionEntity>> cancelSubscription(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        String reason = body.getOrDefault("reason", "Administrative cancellation");
        return ResponseEntity.ok(ApiResponse.success("Subscription canceled", billingService.cancelSubscription(id, reason, actor)));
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
        String content = "========================================================\n" +
                "               HIRRAPP TAX INVOICE                     \n" +
                "========================================================\n\n" +
                "Invoice Number: " + invoiceNo + "\n" +
                "Date: " + new Date() + "\n" +
                "Status: PAID\n\n" +
                "Billed To:\n" +
                "Customer: HirrApp Enterprise Account\n" +
                "Email: billing@hyrrapp.com\n\n" +
                "--------------------------------------------------------\n" +
                "Description                             Amount (INR)\n" +
                "--------------------------------------------------------\n" +
                "Subscription Plan                      ₹ 6,999.00\n" +
                "GST (18%)                              ₹ 1,259.82\n" +
                "--------------------------------------------------------\n" +
                "TOTAL AMOUNT PAID                      ₹ 8,258.82\n" +
                "========================================================\n" +
                "Thank you for choosing HirrApp!\n";

        byte[] pdfBytes = content.getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + invoiceNo + ".txt\"")
                .contentType(MediaType.TEXT_PLAIN)
                .contentLength(pdfBytes.length)
                .body(pdfBytes);
    }

    // 7. Refunds
    @GetMapping("/refunds/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRefundStats() {
        return ResponseEntity.ok(ApiResponse.success("Refund stats retrieved", billingService.getRefundStats()));
    }

    @GetMapping("/refunds")
    public ResponseEntity<ApiResponse<List<RefundEntity>>> getRefunds(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String customerType,
            @RequestParam(required = false) String search) {
        if (status == null && customerType == null && search == null) {
            return ResponseEntity.ok(ApiResponse.success("Refunds retrieved", billingService.getAllRefunds()));
        }
        return ResponseEntity.ok(ApiResponse.success("Filtered refunds retrieved",
                billingService.getFilteredRefunds(status, customerType, search)));
    }

    @GetMapping("/refunds/{id}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRefundDetail(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success("Refund details retrieved", billingService.getRefundDetail(id)));
    }

    @PostMapping("/refunds")
    public ResponseEntity<ApiResponse<RefundEntity>> processRefund(
            @RequestBody Map<String, Object> body,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        Long txId = Long.parseLong(body.get("transactionId").toString());
        String reason = body.getOrDefault("reason", "Customer request").toString();
        String cancellationPolicy = body.getOrDefault("cancellationPolicy", "CANCEL_IMMEDIATELY").toString();
        String adminNotes = body.getOrDefault("adminNotes", "").toString();
        BigDecimal amt = body.get("amount") != null && !body.get("amount").toString().isBlank() ?
                new BigDecimal(body.get("amount").toString()) : null;

        return ResponseEntity.ok(ApiResponse.success("Refund processed successfully",
                billingService.processRefundDetailed(txId, amt, reason, cancellationPolicy, adminNotes, actor)));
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

    @GetMapping("/webhooks/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getWebhookMonitoringStats() {
        return ResponseEntity.ok(ApiResponse.success("Webhook monitoring stats retrieved", billingService.getWebhookMonitoringStats()));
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

    // 14. Billing & Financial Analytics
    @GetMapping("/analytics/summary")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.billing.dto.BillingAnalyticsSummaryDTO>> getAnalyticsSummary(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "true") boolean compare) {
        return ResponseEntity.ok(ApiResponse.success("Analytics summary retrieved",
                billingAnalyticsService.getAnalyticsSummary(period, startDate, endDate, compare)));
    }

    @GetMapping("/analytics/time-series")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.RevenueTimeSeriesPointDTO>>> getAnalyticsTimeSeries(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return ResponseEntity.ok(ApiResponse.success("Analytics time series retrieved",
                billingAnalyticsService.getTimeSeries(period, startDate, endDate)));
    }

    @GetMapping("/analytics/plans")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.PlanPerformanceDTO>>> getPlanPerformance(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return ResponseEntity.ok(ApiResponse.success("Plan performance analytics retrieved",
                billingAnalyticsService.getPlanPerformance(startDate, endDate)));
    }

    @GetMapping("/analytics/usage")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUsageAnalytics() {
        return ResponseEntity.ok(ApiResponse.success("Usage analytics retrieved",
                billingAnalyticsService.getUsageAnalytics()));
    }

    @GetMapping("/quotas")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getTenantQuotas() {
        return ResponseEntity.ok(ApiResponse.success("Tenant quotas retrieved",
                entitlementService.getUsageLimitsOverview()));
    }

    @GetMapping("/analytics/export")
    public ResponseEntity<byte[]> exportAnalyticsCsv(
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            Authentication auth) {
        String actor = auth != null ? auth.getName() : "superadmin@hyrrapp.com";
        byte[] csvData = billingAnalyticsService.exportAnalyticsCsv(period, startDate, endDate, actor);
        String filename = "billing-analytics-report-" + System.currentTimeMillis() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .contentLength(csvData.length)
                .body(csvData);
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
}
