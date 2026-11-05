package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/billing/checkout")
@RequiredArgsConstructor
@Slf4j
public class CustomerCheckoutController {

    private final PaymentOrchestrationService paymentOrchestrationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.security.abuse.BillingAbuseDetectionEngine abuseDetectionEngine;

    @PostMapping("/payment-order")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutOrderResponse>> createPaymentOrder(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @Valid @RequestBody CheckoutOrderRequest request,
            Authentication auth) {
        if (request.getIdempotencyKey() == null && idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()) {
            request.setIdempotencyKey(idempotencyKeyHeader.trim());
        }
        log.info("Received customer checkout order request for planId: {}", request.getPlanId());
        if (abuseDetectionEngine != null) {
            String actorId = auth != null ? auth.getName() : "anonymous";
            abuseDetectionEngine.recordCheckoutCreation(actorId, "0.0.0.0", null);
        }
        CheckoutOrderResponse response = paymentOrchestrationService.createCheckoutOrder(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment order created successfully", response));
    }

    @PostMapping("/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PaymentVerificationResponse>> verifyPayment(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @Valid @RequestBody PaymentVerificationRequest request,
            Authentication auth) {
        if (request.getIdempotencyKey() == null && idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()) {
            request.setIdempotencyKey(idempotencyKeyHeader.trim());
        }
        log.info("Received customer payment verification for providerOrderId: {}", request.getProviderOrderId());
        PaymentVerificationResponse response = paymentOrchestrationService.verifyAndActivatePayment(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment verified and subscription activated successfully", response));
    }

    @GetMapping("/payments/{transactionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerPaymentStatusDto>> getPaymentStatus(
            @PathVariable Long transactionId,
            Authentication auth) {
        CustomerPaymentStatusDto response = paymentOrchestrationService.getCustomerPaymentStatus(transactionId, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment status retrieved", response));
    }

    @PostMapping("/payments/{transactionId}/retry")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutOrderResponse>> retryCheckout(
            @PathVariable Long transactionId,
            Authentication auth) {
        CheckoutOrderResponse response = paymentOrchestrationService.retryCheckout(transactionId, auth);
        return ResponseEntity.ok(ApiResponse.success("Checkout retried successfully", response));
    }
}
