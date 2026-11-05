# Module 26 — Subscription Lifecycle & Scheduling

## 1. Lifecycle Operation Walkthrough

### 1.1 Initial Checkout & Activation
1. Client issues `POST /api/v1/billing/checkout` with `companyId` and `planCode`.
2. Plan validated against `SubscriptionPlanRepository`.
3. `BillingProviderGateway.createCheckoutSession(...)` generates external session and subscription references.
4. `CompanySubscription` saved in `ACTIVE` state with `currentPeriodStart = now`, `currentPeriodEnd = now + 1 month`.
5. `SubscriptionLifecycleHistory` records transition `(null -> ACTIVE)`.
6. Transactional outbox records `subscription.created` and `subscription.activated`.

### 1.2 End-of-Period Cancellation (`CANCEL_SCHEDULED`)
1. User clicks "Cancel Subscription" in frontend setting `immediate: false`.
2. State machine validates `ACTIVE -> CANCEL_SCHEDULED`.
3. Entity updated:
   - `status = CANCEL_SCHEDULED`
   - `cancelRequestedAt = now`
   - `cancelEffectiveAt = currentPeriodEnd`
   - `autoRenew = false`
4. Provider gateway receives cancellation command with `atPeriodEnd = true`.
5. `isEntitled()` remains `true` because `currentPeriodEnd > now()`.
6. Outbox records `subscription.cancellation-scheduled`.

### 1.3 Cancellation Reversal
1. User clicks "Keep Subscription" prior to `cancelEffectiveAt`.
2. State machine validates `CANCEL_SCHEDULED -> ACTIVE`.
3. Entity updated:
   - `status = ACTIVE`
   - `cancelRequestedAt = null`
   - `cancelEffectiveAt = null`
   - `autoRenew = true`
4. Outbox records `subscription.cancellation-reversed`.

### 1.4 Immediate Cancellation
1. Administrative or user-confirmed immediate termination.
2. State machine validates `ACTIVE -> CANCELLED`.
3. Entity updated:
   - `status = CANCELLED`
   - `cancelEffectiveAt = now`
   - `isEntitled()` immediately becomes `false`.
4. Outbox records `subscription.cancelled`.

## 2. Background Scheduling & Overdue Expiration
The `SubscriptionExpiryScheduler` runs periodically (configurable via `hyrrapp.billing.expiry-cron`, defaulting to hourly):
- Queries:
  ```sql
  SELECT s FROM CompanySubscription s 
  WHERE s.status IN ('ACTIVE', 'CANCEL_SCHEDULED', 'PAST_DUE') 
    AND s.currentPeriodEnd < :now
  ```
- Evaluates transition to `EXPIRED`.
- Marks `autoRenew = false`.
- Records audit ledger entry.
- Dispatches `subscription.expired` to outbox.
- Entitlement checks automatically fall back to the FREE tier (3 job posts, no AI matching, no featured posts).

