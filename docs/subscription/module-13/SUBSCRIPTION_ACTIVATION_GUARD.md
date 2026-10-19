# Module 13: Subscription Activation Guard

## 1. Overview

The `SubscriptionActivationGuard` is a centralized security gatekeeper designed to ensure that no code path in HirrApp can activate, renew, or upgrade a paid subscription without authoritative cryptographic and financial evidence.

---

## 2. Protected Code Paths Audited

During the Module 13 security audit, all potential activation pathways were identified and locked down:

1. **Customer Checkout Success Callback** (`/api/billing/checkout/{sessionId}/complete`):
   - Invokes `PaymentOrchestrationService.completePayment()`.
   - Requires valid `razorpay_payment_id` and `razorpay_signature`.
   - Delegates directly to `PaymentVerificationService.verifyPayment()`.
   - Protected by `SubscriptionActivationGuard.assertCanActivate()`.

2. **Checkout Order Placement** (`/api/billing/checkout/{sessionId}/place-order`):
   - Only creates the provider order; strictly prohibited from activating paid access.

3. **Zero-Cost Checkout** (`/api/billing/checkout/{sessionId}/zero-cost`):
   - Permitted only when `pricingSnapshot.payableAmount` equals `0.00` (e.g., 100% coupon or free tier).
   - Generates an audited transaction marked with `PaymentVerificationOutcome.ZERO_COST_VERIFIED`.
   - Passes activation guard under strict zero-cost rules.

4. **Webhooks** (`/api/billing/webhooks/razorpay`):
   - Verified via `RazorpayHelperService.verifyWebhookSignature()`.
   - Must transition transactions through `PaymentVerificationService` before invoking subscription lifecycles.

5. **Super Admin Re-Verification** (`/api/super-admin/billing/payments/{id}/reverify`):
   - Protected by `BillingOwnershipGuard.assertSuperAdmin()`.
   - Re-verifies payment through provider adapter; never bypasses verification via direct status mutation.

---

## 3. Activation Invariants Enforced

Before any call to `subscriptionService.activateSubscription(...)` or plan change execution:

```java
public void assertCanActivate(PaymentTransactionEntity transaction, CheckoutSessionEntity session) {
    if (transaction == null) {
        throw new PaymentVerificationSecurityException(
            PaymentVerificationOutcome.TRANSACTION_NOT_FOUND, 
            "Cannot activate subscription without a valid payment transaction"
        );
    }

    // 1. Transaction Status Invariant
    if (transaction.getStatus() != PaymentStatus.SUCCEEDED) {
        throw new PaymentVerificationSecurityException(
            PaymentVerificationOutcome.PROVIDER_STATUS_UNRESOLVED,
            "Cannot activate subscription when payment status is " + transaction.getStatus()
        );
    }

    // 2. Cryptographic Proof Invariant
    PaymentVerificationOutcome outcome = transaction.getVerificationOutcome();
    if (outcome == null) {
        throw new PaymentVerificationSecurityException(
            PaymentVerificationOutcome.INVALID_SIGNATURE,
            "Transaction is marked SUCCEEDED but lacks cryptographic verification outcome!"
        );
    }

    if (outcome != PaymentVerificationOutcome.VERIFIED_SUCCESS 
            && outcome != PaymentVerificationOutcome.ZERO_COST_VERIFIED
            && outcome != PaymentVerificationOutcome.ALREADY_PROCESSED) {
        throw new PaymentVerificationSecurityException(
            outcome,
            "Payment verification outcome " + outcome + " does not permit subscription activation."
        );
    }

    // 3. Provider Identifier Non-Blank Invariant (for paid transactions)
    if (outcome != PaymentVerificationOutcome.ZERO_COST_VERIFIED) {
        if (!StringUtils.hasText(transaction.getProviderPaymentId()) 
                || !StringUtils.hasText(transaction.getProviderOrderId())) {
            throw new PaymentVerificationSecurityException(
                PaymentVerificationOutcome.PAYMENT_ID_MISMATCH,
                "Paid transaction lacks required provider payment or order identifiers."
            );
        }
    }
}
```

Any violation immediately throws `PaymentVerificationSecurityException` with HTTP 400 Bad Request, halting the transaction and writing a warning to the security audit log.
