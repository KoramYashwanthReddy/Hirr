# Module 14: Event Reconciliation & Payment Lifecycle Integration

## 1. Event Reconciliation Architecture

Once a webhook event is durably ingested (`status = ACCEPTED`), the `WebhookEventProcessingService` reconciles the incoming provider event data with the internal database records before making any state mutations.

### Key Principle: Trust but Authoritatively Verify
A valid HMAC signature proves that the event came from the provider; it does **not** prove that the internal payment order was paid in the correct amount, or that the billing account ownership matches. Authoritative reconciliation is mandatory.

---

## 2. Invariant & Cross-Field Validations

During reconciliation of payment capture/success events (`payment.captured`, `payment_intent.succeeded`):

1. **Transaction & Order Resolution**:
   - Resolve internal `PaymentTransaction` using `providerOrderId` or `providerPaymentId`.
   - Ensure the transaction exists in the database. If missing, transition to `FAILED` with error category `TRANSACTION_NOT_FOUND`.

2. **Monetary Precision & Exact Amount Matching**:
   - Compare the provider's reported amount with the internal transaction's expected amount.
   - Use `BigDecimal.compareTo(expectedAmount) == 0`.
   - Never use floating point or allow tolerances. An amount mismatch triggers immediate rejection (`AMOUNT_MISMATCH`) and prevents payment or subscription activation.

3. **Currency Validation**:
   - Verify that the provider currency (e.g., `"INR"`, `"USD"`) matches the internal transaction's currency code (case-insensitive).
   - Currency mismatch triggers `CURRENCY_MISMATCH`.

4. **Tenant & Billing Account Ownership**:
   - Verify that the transaction is bound to a valid `BillingAccount`. Cross-tenant manipulation is strictly prevented.

5. **Stale Event Protection**:
   - Events delivered out of order must not revert terminal or newer states.
   - For instance, if an internal transaction has already reached `SUCCEEDED` (e.g., via synchronous Module 13 customer checkout completion), a delayed `payment.failed` webhook cannot revert the transaction to `FAILED` without manual dispute/chargeback verification.
   - Similarly, duplicate `payment.captured` webhooks do not repeat side effects.

---

## 3. Subscription Lifecycle Integration (Module 13 Guard)

Under no circumstances may a webhook controller or processor activate a subscription directly.

```mermaid
flowchart TD
    W[Durable Webhook Event] --> A[WebhookEventProcessingService]
    A --> B{Amount & Currency Valid?}
    B -- No --> C[Fail Event: AMOUNT_MISMATCH]
    B -- Yes --> D[Module 13 PaymentVerificationEngine]
    D --> E{Authoritative Verification Passed?}
    E -- No --> F[Fail Event: VERIFICATION_FAILED]
    E -- Yes --> G[Module 13 SubscriptionActivationGuard]
    G --> H{Subscription Incomplete / Inactive?}
    H -- Yes --> I[SubscriptionService.activateSubscription]
    H -- No --> J[Log Already Active - Idempotent Pass]
    I --> K[Mark Webhook Event PROCESSED]
    J --> K
```

### Safety Rules Enforced:
1. `SubscriptionActivationGuard.validateForActivation(...)` is invoked with the verified payment transaction.
2. The transaction must have `verificationOutcome == VERIFIED_SUCCESS`.
3. If already active, idempotent handling logs the occurrence and skips duplicate activation without error.
4. If the subscription was cancelled or expired, reactivation requires a new order/checkout session.
