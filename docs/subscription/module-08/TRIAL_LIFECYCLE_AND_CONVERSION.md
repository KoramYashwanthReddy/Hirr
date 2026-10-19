# Module 08 — Trial Lifecycle Transitions & Verified Conversion

## 1. Lifecycle State Machine Integration

Module 08 directly integrates with the Module 03 Subscription State Machine (`SubscriptionTransitionPolicy`). It introduces zero competing state machines and reuses the authoritative `SubscriptionStatus` enums:

```mermaid
stateDiagram-v2
    [*] --> TRIALING: Start Eligible Trial (paymentStatus = TRIAL, price = 0.00)
    TRIALING --> ACTIVE: Verified Payment Conversion (status = ACTIVE, paymentStatus = PAID)
    TRIALING --> CANCELED: Customer Cancels Trial (status = CANCELED)
    TRIALING --> EXPIRED: Background Expiration Processor (boundary exceeded, status = EXPIRED)
    EXPIRED --> ACTIVE: Post-Expiration Paid Conversion (verified payment required)
```

---

## 2. Trial Activation Workflow

When an eligible user requests a trial:
1. `SubscriptionTrialService.startTrial(request, auth)` evaluates eligibility.
2. Resolves or provisions the authoritative billing account via `BillingAccountService`.
3. Computes trial boundary using calendar-aware duration:
   `trialEndDate = now.plusDays(plan.getTrialPeriodDays())`.
4. Creates `SubscriptionEntity` in status `TRIALING` with:
   - `paymentStatus = "TRIAL"`
   - `currentPrice = BigDecimal.ZERO`
   - `trialExpirationDate = trialEndDate`
   - `nextBillingDate = trialEndDate`
   - `billingAnchorDay = trialEndDate.getDayOfMonth()`
5. Inserts `BillingTrialHistoryEntity` in status `ACTIVE`.
6. Dispatches structured audit log event `START_TRIAL`.

---

## 3. Verified Trial-to-Paid Conversion (The Zero Fake Payments Rule)

A trial ending does NOT mean payment succeeded. Automatic conversions without pre-authorized recurring mandates or explicit verified checkout are strictly prohibited to avoid chargebacks and unauthorized charges.

### Conversion Execution Steps:
1. User supplies `ConvertTrialRequest` containing `subscriptionId` and `providerPaymentId` (e.g., Razorpay/Stripe verified transaction reference).
2. `ownershipGuard.verifySubscriptionAccess(subscription)` ensures the authenticated user is the legitimate owner.
3. System validates that `providerPaymentId` is non-null and non-blank.
4. `pricingEngineService.resolvePrice()` resolves the authoritative price snapshot for the chosen billing interval and currency.
5. `PaymentTransactionEntity` is created and saved with `TransactionStatus.SUCCEEDED` and `TransactionType.SUBSCRIPTION_PAYMENT`.
6. Official tax invoice `InvoiceEntity` is generated and saved with `InvoiceStatus.PAID`.
7. Subscription transitions from `TRIALING` or `EXPIRED` to `ACTIVE`:
   - `status = SubscriptionStatus.ACTIVE`
   - `paymentStatus = "PAID"`
   - `currentPrice = chargeAmount`
   - `currentPeriodStart = now`
   - `currentPeriodEnd = nextPeriodEnd` (calculated via `BillingScheduleCalculator`)
   - `lastSuccessfulRenewalDate = now`
8. `BillingTrialHistoryEntity` transitions to `TrialStatus.CONVERTED` recording `convertedAt` and `convertedTransactionId`.

---

## 4. Idempotent Expiration Processing

A scheduled background job or admin action (`POST /api/super-admin/billing/trials/process-expirations`) calls `processExpiredTrials()`:
1. Executes an indexed query:
   `findByNextBillingDateBeforeAndStatusIn(now, List.of(SubscriptionStatus.TRIALING))`
2. Bounded and paginated, preventing full table scans in memory.
3. Sets `sub.setStatus(SubscriptionStatus.EXPIRED)` and updates `BillingTrialHistoryEntity.setStatus(TrialStatus.EXPIRED)`.
4. **Zero Fake Invoices:** Never creates synthetic payments or charges users unexpectedly.
5. Idempotent and safe to retry repeatedly across multiple instances.
