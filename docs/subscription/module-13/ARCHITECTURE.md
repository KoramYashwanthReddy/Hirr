# Module 13: Cryptographic Payment Verification & Fail-Closed Security Engine — Architecture

## 1. Executive Summary

Module 13 establishes a cryptographic payment verification boundary and fail-closed security engine for HirrApp's enterprise billing and subscription platform. It resolves the fundamental boundary between an attempted external payment and authoritative, confirmed financial proof required for subscription activation or renewal.

Untrusted inputs from web browsers, front-end callbacks, and external query parameters are strictly barred from granting access or mutating transaction states. Every payment confirmation must satisfy a centralized cryptographic signature verification check, authoritative server-to-server validation (order ID, payment ID, exact minor-unit monetary amount, currency, and provider capture status), multi-tenant isolation guardrails, and centralized subscription activation guards.

---

## 2. Core Architectural Pillars

```
+-----------------------------------------------------------------------------------------+
|                                    Client Tier / Webhook                                |
|          - Razorpay Checkout Modal                                                      |
|          - Customer Checkout Success Redirect (upgrade.js)                              |
|          - Provider Webhooks                                                            |
+-----------------------------------------------------------------------------------------+
                                             |
                                             v  (Raw untrusted payload & signatures)
+-----------------------------------------------------------------------------------------+
|                                    Controller Tier                                      |
|          - CheckoutCustomerController (/api/billing/checkout/...)                       |
|          - PaymentAdminController (/api/super-admin/billing/payments/...)               |
+-----------------------------------------------------------------------------------------+
                                             |
                                             v
+-----------------------------------------------------------------------------------------+
|                  PaymentVerificationService (Central Security Boundary)                 |
|                                                                                         |
|  1. Tenant Isolation & IDOR Check:                                                      |
|     - BillingOwnershipGuard.assertOwnership(billingAccountId)                          |
|                                                                                         |
|  2. Fail-Closed Secret Validation:                                                      |
|     - Ensure Key Secret is configured; blank/null => FAIL_CLOSED_MISSING_SECRET        |
|                                                                                         |
|  3. Constant-Time Cryptographic MAC Verification:                                       |
|     - HmacSHA256(orderId + "|" + paymentId, secret)                                    |
|     - MessageDigest.isEqual(computedBytes, providedBytes)                               |
|                                                                                         |
|  4. Authoritative Server-to-Server Invariant Validation:                                |
|     - Expected Order ID == Provider Order ID                                            |
|     - Expected Payment ID == Provider Payment ID                                        |
|     - Expected Amount == Authoritative Amount (Minor units / Decimal comparison)        |
|     - Expected Currency == Authoritative Currency                                       |
|                                                                                         |
|  5. Terminal State & Idempotency Safeguards:                                            |
|     - Terminal transactions (SUCCEEDED) return idempotent ALREADY_PROCESSED             |
|                                                                                         |
|  6. Durable Audit Persistence:                                                          |
|     - Persists PaymentVerificationOutcome, verificationMethod, discrepancyReason,       |
|       verifiedAt timestamp, and verifiedBy actor into billing_payment_transactions      |
+-----------------------------------------------------------------------------------------+
                                             |
                                             v (Verified Result)
+-----------------------------------------------------------------------------------------+
|                           SubscriptionActivationGuard                                   |
|                                                                                         |
|  Pre-Activation Gatekeeper:                                                             |
|  - Invariant 1: Payment Status MUST be SUCCEEDED                                        |
|  - Invariant 2: Cryptographic Proof Outcome MUST be VERIFIED_SUCCESS or ZERO_COST       |
|  - Invariant 3: Provider Payment ID & Order ID MUST be non-blank                        |
|  - Invariant 4: Associated Checkout Session status MUST be COMPLETED or ZERO_COST       |
|                                                                                         |
|  Failure Action: Throws PaymentVerificationSecurityException; Activation HALTED.         |
+-----------------------------------------------------------------------------------------+
                                             |
                                             v (If All Guards Pass)
+-----------------------------------------------------------------------------------------+
|                         Subscription Lifecycle & Entitlements                           |
|          - SubscriptionEntity transitioned to ACTIVE                                    |
|          - Quotas & plan entitlements provisioned                                       |
|          - Invoice finalized & published                                                |
+-----------------------------------------------------------------------------------------+
```

---

## 3. Threat Model and Mitigations

| Threat | Attack Vector | Security Control in Module 13 |
|---|---|---|
| **Forged Success Callback** | Attacker calls `/complete` with forged `razorpay_payment_id`. | `PaymentVerificationService` verifies cryptographic HMAC signature using server-side secret with `MessageDigest.isEqual`. |
| **MAC Timing Attack** | Attacker measures `String.equals()` microsecond response deltas to infer valid HMAC bytes. | Bytes normalized to UTF-8 and compared using constant-time `MessageDigest.isEqual`. |
| **Missing Secret Fail-Open** | Unset `app.payment.razorpay.key-secret` in dev/staging inadvertently permits unverified transactions. | Explicit fail-closed check: if secret is null or blank, verification immediately returns `FAIL_CLOSED_MISSING_SECRET` and throws `PaymentVerificationSecurityException`. |
| **Amount Tampering** | Attacker initiates order for ₹100, alters payment payload to ₹1, and submits signature. | Strict authorative server-side amount comparison (`compareTo` == 0). Discrepancy triggers `AMOUNT_MISMATCH`. |
| **Currency Tampering** | Attacker pays 100 USD instead of 100 EUR, or attempts multi-currency bypass. | Case-insensitive ISO currency code equality check. Discrepancy triggers `CURRENCY_MISMATCH`. |
| **Cross-Order Replay** | Attacker uses a valid payment ID from a prior small purchase to confirm a high-tier subscription. | Provider order ID and payment ID must match expected checkout transaction record. |
| **Cross-Tenant IDOR** | Customer A attempts to verify or complete an order belonging to Customer B. | `BillingOwnershipGuard` enforces account ownership against JWT authentication context. |
| **Bypass of Activation Logic** | Direct internal calls or legacy endpoints attempt to activate subscription without payment proof. | `SubscriptionActivationGuard.assertCanActivate()` rejects any activation attempt lacking `VERIFIED_SUCCESS` or `ZERO_COST_VERIFIED`. |
| **Replay / Duplicate Finalization** | Multiple simultaneous callbacks or webhook retries trigger duplicate subscription extensions. | Idempotent terminal state detection: previously `SUCCEEDED` transactions return verified outcome `ALREADY_PROCESSED` without re-invoking lifecycle side effects. |
