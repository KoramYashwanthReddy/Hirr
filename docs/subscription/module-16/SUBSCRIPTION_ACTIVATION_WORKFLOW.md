# SUBSCRIPTION ACTIVATION WORKFLOW

## Module 16 — HirrApp Subscription Platform

---

## 1. Activation Invariants & Prerequisites

Before activating any subscription, `SubscriptionActivationServiceImpl` enforces 6 mandatory fail-closed invariants:

1. **Billing Account Validation**:
   - Billing account exists in database.
   - Status must be `ACTIVE` (not `SUSPENDED` or `TERMINATED`).

2. **Authoritative Payment Verification Proof (Module 13)**:
   - Payment transaction must exist with `TransactionStatus.SUCCEEDED`.
   - `verificationOutcome` must equal `VERIFIED_SUCCESS` (HMAC cryptographic verification completed).
   - If `paymentTransactionId` is omitted, the activation must be explicitly authorized as a `zero-cost` trial/promotional order.

3. **Ownership Cross-Check**:
   - `tx.billingAccountId == cmd.billingAccountId`. Mismatched account IDs fail closed with `ACCOUNT_MISMATCH`.

4. **Currency & Amount Validation**:
   - `tx.currency.equalsIgnoreCase(expectedCurrency)`.
   - `tx.amount.compareTo(expectedPrice) == 0`. Mismatched pricing fails closed with `AMOUNT_MISMATCH`.

5. **Lifecycle State Transition (Module 03)**:
   - Existing subscription must be in an activatable state (e.g., `PENDING`, `EXPIRED`, `TRIALING`).
   - If already `ACTIVE`, the operation returns the existing activation result idempotently without duplicate side-effects.

6. **Idempotency Guard (Module 15)**:
   - Repeated requests with the same `idempotencyKey` replay the exact cached response.

---

## 2. Activation Step-by-Step Flow

```
1. Client/Webhook sends activation request
   |
2. SubscriptionActivationService.activateSubscription(cmd, auth)
   |--> Validate Account
   |--> Validate Transaction & Cryptographic Proof
   |--> Validate Amount, Currency, and Tenant Ownership
   |
3. Resolve SubscriptionEntity
   |--> If existing sub is ACTIVE -> return cached result idempotently
   |--> If PENDING/NEW -> transition to ACTIVE, compute startDate & renewalDate
   |
4. SubscriptionLifecycleService.save(subscription)
   |
5. EntitlementProvisioningService.onSubscriptionActivated(subscription, opRef)
   |--> Derive capabilities & limits from Plan & Plan Version
   |--> Upsert into billing_subscription_entitlements
   |
6. Invalidate Tenant Entitlement Cache
   |
7. Return SubscriptionActivationResult
```
