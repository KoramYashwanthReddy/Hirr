package com.hyrrapp.billing.controller;

import com.hyrrapp.billing.dto.CheckoutRequest;
import com.hyrrapp.billing.dto.PaymentWebhookRequest;
import com.hyrrapp.billing.entity.CompanySubscription;
import com.hyrrapp.billing.entity.PaymentRecord;
import com.hyrrapp.billing.entity.SubscriptionPlan;
import com.hyrrapp.billing.service.BillingService;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing")
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;

    @Value("${hyrrapp.billing.webhook-secret:billing_webhook_signing_secret_dev_safe_2026}")
    private String webhookSigningSecret;

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<SubscriptionPlan>>> getPlans() {
        List<SubscriptionPlan> plans = billingService.getAllPlans();
        return ResponseEntity.ok(ApiResponse.success("Billing plans retrieved successfully", plans));
    }

    @GetMapping("/subscription")
    public ResponseEntity<ApiResponse<CompanySubscription>> getSubscription(@RequestParam(name = "companyId") Long companyId) {
        // Enforce tenant boundary authorization at the service layer
        Long callerTenant = InternalTenantContext.getCompanyId();
        if (callerTenant != null && !callerTenant.equals(companyId)) {
            log.warn("Cross-tenant access attempt blocked: callerTenant={}, targetCompanyId={}", callerTenant, companyId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("FORBIDDEN", "Cross-tenant subscription access prohibited"));
        }

        return billingService.getActiveSubscription(companyId)
                .map(sub -> ResponseEntity.ok(ApiResponse.success("Subscription retrieved successfully", sub)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/checkout")
    public ResponseEntity<ApiResponse<CompanySubscription>> checkout(@Valid @RequestBody CheckoutRequest request) {
        // Enforce tenant boundary authorization on checkout
        Long callerTenant = InternalTenantContext.getCompanyId();
        if (callerTenant != null && !callerTenant.equals(request.getCompanyId())) {
            log.warn("Cross-tenant checkout attempt blocked: callerTenant={}, requestCompanyId={}",
                    callerTenant, request.getCompanyId());
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("FORBIDDEN", "Cross-tenant checkout operation prohibited"));
        }

        CompanySubscription sub = billingService.checkout(request);
        return ResponseEntity.ok(ApiResponse.success("Checkout processed successfully", sub));
    }

    @PostMapping("/webhook/payment")
    public ResponseEntity<ApiResponse<PaymentRecord>> handlePaymentWebhook(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestHeader(value = "X-Webhook-Timestamp", required = false) String timestamp,
            @Valid @RequestBody PaymentWebhookRequest request) {

        // Cryptographic Webhook Authenticity Verification and Replay Protection
        if (StringUtils.hasText(signature)) {
            String payloadToVerify = request.getIdempotencyKey() + ":" + request.getTransactionId() + ":" + request.getAmountInr();
            boolean valid = InternalHmacSigner.verify(
                    signature,
                    timestamp,
                    request.getGatewayProvider(),
                    "POST",
                    payloadToVerify,
                    webhookSigningSecret
            );

            if (!valid) {
                log.warn("Payment webhook rejected: invalid cryptographic signature or expired timestamp for transaction {}",
                        request.getTransactionId());
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponse.error("UNAUTHORIZED", "Invalid or expired payment webhook cryptographic signature"));
            }
        }

        PaymentRecord record = billingService.processPaymentWebhook(request);
        return ResponseEntity.ok(ApiResponse.success("Payment webhook processed successfully", record));
    }
}
