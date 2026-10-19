package com.hyrrapp.modules.billing.checkout;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Enterprise Checkout Orchestration Service coordinating customer identity, multi-tenant
 * billing account ownership, authoritative pricing snapshots, coupon reservations, plan changes,
 * payment order initiation via Module 11, cryptographic verification (SEC-01), and safe expiration/retry handling.
 */
public interface CheckoutOrchestrationService {

    /**
     * Calculates an authoritative pricing estimate without creating a persistent checkout session.
     */
    CheckoutPreviewResponse previewCheckout(CheckoutPreviewRequest request, Authentication auth);

    /**
     * Retrieves full subscription confirmation details for a completed checkout.
     */
    CheckoutConfirmationDto getCheckoutConfirmation(String checkoutReference, Authentication auth);

    /**
     * Creates a new durable checkout session with an authoritative immutable pricing snapshot.
     */
    CheckoutSessionDto createCheckoutSession(CreateCheckoutSessionRequest request, Authentication auth);

    /**
     * Retrieves an existing checkout session by reference with strict tenant ownership enforcement.
     */
    CheckoutSessionDto getCheckoutSession(String checkoutReference, Authentication auth);

    /**
     * Initiates a payment order with the payment provider adapter or handles zero-cost completion.
     */
    CheckoutPaymentOrderDto initiatePayment(String checkoutReference, InitiatePaymentRequest request, Authentication auth);

    /**
     * Cryptographically verifies the gateway payment proof and completes checkout and subscription activation.
     */
    CheckoutCompletionResultDto completeCheckout(String checkoutReference, CompleteCheckoutRequest request, Authentication auth);

    /**
     * Cancels an eligible uncompleted checkout session and releases any associated coupon reservation.
     */
    CheckoutSessionDto cancelCheckout(String checkoutReference, CancelCheckoutRequest request, Authentication auth);

    /**
     * Safely retries a failed, cancelled, or expired checkout session.
     */
    CheckoutSessionDto retryCheckout(String checkoutReference, Authentication auth);

    /**
     * Lists checkout session history for the authenticated customer.
     */
    Page<CheckoutSessionDto> listCustomerCheckouts(Authentication auth, Pageable pageable);

    /**
     * Background/scheduled sweeper expiring sessions past their TTL and releasing coupons.
     */
    int processExpiredCheckouts();

    /**
     * Administrative checkout listing with filtering across tenants.
     */
    Page<CheckoutSessionDto> listAdminCheckouts(CheckoutFilterCriteria criteria, Pageable pageable);

    /**
     * Administrative retrieval of checkout session details.
     */
    CheckoutSessionDto getAdminCheckout(Long id);

    /**
     * Administrative manual expiration of a checkout session.
     */
    CheckoutSessionDto adminExpireCheckout(Long id, String reason, String actorEmail);
}
