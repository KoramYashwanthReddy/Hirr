package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.payment.PaymentOrchestrationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Canonical Payment Controller implementing Module 29 Section 16 specification:
 * - POST /api/v1/payments (or /initiate)
 * - POST /api/v1/payments/verify
 * - GET  /api/v1/payments/{transactionId}
 * - GET  /api/v1/payments (or /history)
 * - POST /api/v1/payments/{transactionId}/retry
 * - POST /api/v1/payments/{transactionId}/cancel
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/payments", "/api/v1/billing/payments"})
@RequiredArgsConstructor
public class CanonicalPaymentController {

    private final PaymentOrchestrationService paymentOrchestrationService;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final TransactionCustomerController transactionCustomerController;

    @PostMapping({"", "/initiate"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutOrderResponse>> initiatePayment(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @Valid @RequestBody CheckoutOrderRequest request,
            Authentication auth) {
        if (request.getIdempotencyKey() == null && idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()) {
            request.setIdempotencyKey(idempotencyKeyHeader.trim());
        }
        log.info("Canonical payment initiation request for planId: {}", request.getPlanId());
        CheckoutOrderResponse response = paymentOrchestrationService.createCheckoutOrder(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment session initiated successfully", response));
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
        log.info("Canonical payment verification request for providerOrderId: {}", request.getProviderOrderId());
        PaymentVerificationResponse response = paymentOrchestrationService.verifyAndActivatePayment(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment verified and subscription activated successfully", response));
    }

    @GetMapping("/{transactionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CustomerPaymentStatusDto>> getPaymentStatus(
            @PathVariable Long transactionId,
            Authentication auth) {
        log.info("Canonical payment status request for transactionId: {}", transactionId);
        CustomerPaymentStatusDto response = paymentOrchestrationService.getCustomerPaymentStatus(transactionId, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment status retrieved successfully", response));
    }

    @GetMapping({"", "/history"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CustomerTransactionResponseDto>>> listPaymentHistory(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            Authentication auth) {
        return transactionCustomerController.getCustomerTransactions(
                companyId, billingAccountId, status, page, size, search, auth
        );
    }

    @PostMapping("/{transactionId}/retry")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutOrderResponse>> retryPayment(
            @PathVariable Long transactionId,
            Authentication auth) {
        log.info("Canonical payment retry request for transactionId: {}", transactionId);
        CheckoutOrderResponse response = paymentOrchestrationService.retryCheckout(transactionId, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment checkout retried successfully", response));
    }

    @PostMapping("/{transactionId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<String>> cancelPaymentAttempt(
            @PathVariable Long transactionId,
            Authentication auth) {
        PaymentTransactionEntity tx = paymentTransactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));
        billingOwnershipGuard.assertCanAccessTransaction(auth, tx);

        if (tx.getStatus() == TransactionStatus.PENDING) {
            tx.setStatus(TransactionStatus.CANCELED);
            tx.setFailureReason("Customer cancelled checkout attempt");
            paymentTransactionRepository.save(tx);
            return ResponseEntity.ok(ApiResponse.success("Checkout attempt cancelled successfully", tx.getTransactionNo()));
        } else {
            return ResponseEntity.badRequest().body(ApiResponse.error("Only pending payment attempts can be cancelled"));
        }
    }
}
