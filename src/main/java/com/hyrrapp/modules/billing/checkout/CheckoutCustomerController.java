package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/billing/checkouts")
@RequiredArgsConstructor
@Slf4j
public class CheckoutCustomerController {

    private final CheckoutOrchestrationService checkoutService;

    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutPreviewResponse>> previewCheckout(
            @Valid @RequestBody CheckoutPreviewRequest request,
            Authentication auth) {
        log.info("Calculating authoritative checkout preview for planId: {}", request.getPlanId());
        CheckoutPreviewResponse preview = checkoutService.previewCheckout(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Authoritative checkout preview calculated", preview));
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutSessionDto>> createCheckoutSession(
            @Valid @RequestBody CreateCheckoutSessionRequest request,
            Authentication auth) {
        log.info("Received request to create checkout session for planId: {}", request.getPlanId());
        CheckoutSessionDto session = checkoutService.createCheckoutSession(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Checkout session created successfully", session));
    }

    @GetMapping("/{checkoutReference}/confirmation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutConfirmationDto>> getCheckoutConfirmation(
            @PathVariable String checkoutReference,
            Authentication auth) {
        log.info("Retrieving checkout confirmation for reference: {}", checkoutReference);
        CheckoutConfirmationDto confirmation = checkoutService.getCheckoutConfirmation(checkoutReference, auth);
        return ResponseEntity.ok(ApiResponse.success("Subscription confirmation retrieved", confirmation));
    }

    @GetMapping("/{checkoutReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutSessionDto>> getCheckoutSession(
            @PathVariable String checkoutReference,
            Authentication auth) {
        CheckoutSessionDto session = checkoutService.getCheckoutSession(checkoutReference, auth);
        return ResponseEntity.ok(ApiResponse.success("Checkout session retrieved", session));
    }

    @PostMapping("/{checkoutReference}/payment")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutPaymentOrderDto>> initiatePayment(
            @PathVariable String checkoutReference,
            @RequestBody(required = false) InitiatePaymentRequest request,
            Authentication auth) {
        log.info("Initiating payment order for checkout reference: {}", checkoutReference);
        CheckoutPaymentOrderDto orderDto = checkoutService.initiatePayment(checkoutReference, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Payment order initiated successfully", orderDto));
    }

    @PostMapping("/{checkoutReference}/complete")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutCompletionResultDto>> completeCheckout(
            @PathVariable String checkoutReference,
            @Valid @RequestBody CompleteCheckoutRequest request,
            Authentication auth) {
        log.info("Completing checkout verification for reference: {}", checkoutReference);
        CheckoutCompletionResultDto result = checkoutService.completeCheckout(checkoutReference, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Checkout completed successfully", result));
    }

    @PostMapping("/{checkoutReference}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutSessionDto>> cancelCheckout(
            @PathVariable String checkoutReference,
            @RequestBody(required = false) CancelCheckoutRequest request,
            Authentication auth) {
        log.info("Cancelling checkout reference: {}", checkoutReference);
        CheckoutSessionDto cancelled = checkoutService.cancelCheckout(checkoutReference, request, auth);
        return ResponseEntity.ok(ApiResponse.success("Checkout session cancelled", cancelled));
    }

    @PostMapping("/{checkoutReference}/retry")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CheckoutSessionDto>> retryCheckout(
            @PathVariable String checkoutReference,
            Authentication auth) {
        log.info("Retrying checkout reference: {}", checkoutReference);
        CheckoutSessionDto retried = checkoutService.retryCheckout(checkoutReference, auth);
        return ResponseEntity.ok(ApiResponse.success("Checkout retried successfully", retried));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<CheckoutSessionDto>>> listCustomerCheckouts(
            Authentication auth,
            Pageable pageable) {
        Page<CheckoutSessionDto> page = checkoutService.listCustomerCheckouts(auth, pageable);
        return ResponseEntity.ok(ApiResponse.success("Customer checkouts retrieved", page));
    }
}
