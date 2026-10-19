# Module 14: Durable Webhook Ingestion & Signature Verification Engine — Architecture

## 1. Executive Summary

Module 14 implements a durable, authenticated, fault-tolerant webhook ingestion and processing pipeline for HirrApp's subscription and billing platform. 

Payment gateways (such as Razorpay) communicate asynchronous payment status updates (`payment.captured`, `order.paid`, `payment.failed`, `refund.processed`) through HTTP POST webhooks. Module 14 ensures that no external provider notification is silently dropped, acknowledged without durable persistence, processed out of order, or able to bypass cryptographic and financial verification checks.

---

## 2. End-to-End Processing Flow

```
+---------------------------------------------------------------------------------------------------+
|                                  External Payment Provider (e.g. Razorpay)                        |
|   POST /api/v1/webhooks/payments/razorpay                                                         |
|   Headers: X-Razorpay-Signature: <HMAC>, X-Razorpay-Event-Id: <EventID>                           |
|   Body: Raw JSON payload                                                                          |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
|                                  PaymentWebhookController (Ingress)                               |
|   - Max body size check (<= 256KB)                                                                |
|   - Preserves exact raw payload UTF-8 bytes                                                       |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
|                            WebhookIngestionService (Ingestion & Security)                         |
|                                                                                                   |
|  1. Secret Resolution & Fail-Closed Guard:                                                        |
|     - Ensure razorpay_webhook_secret is configured; missing/blank => 400 Bad Request.             |
|                                                                                                   |
|  2. Constant-Time Cryptographic MAC Verification:                                                 |
|     - HmacSHA256(rawBytes, secret)                                                                |
|     - MessageDigest.isEqual(computedSignature, providedSignature)                                |
|     - Discrepancy => 400 Bad Request (strictly rejected before persistence)                       |
|                                                                                                   |
|  3. Deduplication Check:                                                                          |
|     - Query billing_webhook_events by (provider, provider_event_id)                               |
|     - If existing found: return idempotent 200 OK without re-executing financial side effects.    |
|                                                                                                   |
|  4. Durable Persistence:                                                                          |
|     - Insert billing_webhook_events entity with status ACCEPTED                                    |
|     - Enforce database UNIQUE constraint: uq_billing_webhook_provider_event                       |
|     - Commit transaction to disk before sending HTTP 200 OK acknowledgement!                       |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
|                        WebhookEventProcessingService (Reconciliation Engine)                      |
|                                                                                                   |
|  1. Claim Event Lease:                                                                            |
|     - Transition status from ACCEPTED to PROCESSING (atomic state transition)                     |
|     - Increment attempt_count                                                                     |
|                                                                                                   |
|  2. Parse Entity & Extract Metadata:                                                              |
|     - Extract payment ID, order ID, amount (paise), currency                                      |
|                                                                                                   |
|  3. Transaction & Invariant Reconciliation:                                                       |
|     - Match PaymentTransactionEntity by orderId or paymentId                                      |
|     - Amount Invariant: expectedAmount.compareTo(webhookAmount) == 0                              |
|     - Currency Invariant: expectedCurrency.equalsIgnoreCase(webhookCurrency)                      |
|     - Discrepancy => Mark event FAILED (AMOUNT_MISMATCH / CURRENCY_MISMATCH)                      |
|                                                                                                   |
|  4. Stale Notification Protection:                                                                |
|     - If transaction is already SUCCEEDED, do not revert or duplicate.                            |
|     - If transaction is REFUNDED, do not re-activate.                                             |
|                                                                                                   |
|  5. Subscription Activation Gatekeeper:                                                           |
|     - Invoke SubscriptionActivationGuard.assertPaymentVerifiedBeforeActivation(tx)                |
|     - Transition PaymentTransactionEntity to SUCCEEDED with outcome VERIFIED_SUCCESS              |
|     - Transition CheckoutSessionEntity to COMPLETED                                               |
|     - Transition SubscriptionEntity to ACTIVE                                                     |
|     - Finalize invoice and provision entitlements                                                 |
|     - Mark event PROCESSED with processed_at timestamp                                            |
+---------------------------------------------------------------------------------------------------+
                                                  | (On Transient Failure)
                                                  v
+---------------------------------------------------------------------------------------------------+
|                         WebhookRetryScheduler (Backoff & Dead-Letter)                             |
|                                                                                                   |
|  - Bounded exponential backoff: delay = min(10s * 2^(attempts-1), 3600s)                          |
|  - If attempt_count < 5: Mark RETRY_SCHEDULED with next_retry_at                                  |
|  - If attempt_count >= 5: Transition to DEAD_LETTERED with MAX_RETRIES_EXHAUSTED                  |
|  - Reclaims stale leases (PROCESSING > 5m)                                                        |
|  - Super Admin manual re-processing endpoint: POST /api/super-admin/billing/webhooks/{id}/retry    |
+---------------------------------------------------------------------------------------------------+
```

---

## 3. Threat Model and Mitigations

| Threat | Attack Vector | Security Control in Module 14 |
|---|---|---|
| **Forged Webhook Notification** | Attacker sends fake `payment.captured` event to trigger free subscription. | Raw body HMAC-SHA256 signature verification using constant-time `MessageDigest.isEqual`. Non-matching signatures return HTTP 400 Bad Request. |
| **MAC Timing Attack** | Attacker measures timing deltas on `String.equals()` character comparisons. | Byte-level constant-time comparison via `MessageDigest.isEqual`. |
| **Missing Secret Fail-Open** | Missing webhook secret in configuration mistakenly permits events. | Strict fail-closed check: if secret is null or blank, ingestion immediately halts with 400 Bad Request. |
| **Denial of Service / Memory Exhaustion** | Attacker sends multi-megabyte payloads to exhaust heap memory. | Hard payload limit enforced: payloads exceeding 256KB are rejected before parsing. |
| **Replay & Duplicate Delivery** | Provider retries webhook or attacker replays valid payload. | Database-enforced `UNIQUE(provider, provider_event_id)` constraint. Deduplication check returns idempotent 200 OK without re-executing lifecycle side effects. |
| **Amount Tampering** | Attacker pays ₹1 for a ₹2,999 plan; webhook arrives with `amount: 100`. | Exact minor-unit to major-unit conversion (`paise / 100`) and authoritative `BigDecimal.compareTo` check. Discrepancy immediately sets `FAILED` (`AMOUNT_MISMATCH`) and blocks activation. |
| **Currency Tampering** | Attacker pays in cheaper currency (e.g. USD instead of EUR). | Case-insensitive ISO currency code verification. Discrepancy sets `FAILED` (`CURRENCY_MISMATCH`). |
| **Stale Event Overwrite** | Late-arriving `payment.failed` event arrives after transaction already completed. | State machine invariant: terminal status `SUCCEEDED` cannot be downgraded by delayed failures. |
| **Worker Crash Abandonment** | Worker crashes after receiving event or during execution. | Events are persisted durably as `ACCEPTED` before HTTP 200 OK. Background scheduler polls and reclaims abandoned processing claims. |
| **Unauthorized Administrative Override** | Non-admin attempts to re-trigger or modify webhook events. | Super Admin endpoints enforce `@PreAuthorize("hasRole('SUPER_ADMIN')")` and `BillingOwnershipGuard.assertSuperAdmin()`. |
