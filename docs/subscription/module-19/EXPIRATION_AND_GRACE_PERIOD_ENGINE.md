# HirrApp Module 19 — Expiration & Grace-Period Engine

## 1. Durable Expiration Processing

The lifecycle processor (`SubscriptionLifecycleScheduler` running `SubscriptionLifecycleManager`) runs scheduled sweeps to transition subscriptions across lifecycle boundaries.

### Background Sweep Processors

#### 1. Scheduled Cancellation Finalization
- **Method**: `processDueScheduledCancellations(LocalDateTime now)`
- **Query**: Subscriptions where `status = 'CANCEL_SCHEDULED'` and `cancellationEffectiveDate <= :now`
- **Actions**:
  - Transition status to `CANCELED`.
  - Record cancellation record status as `COMPLETED` with execution timestamp.
  - Call `entitlementProvisioningService.onSubscriptionCancelled(sub, true)` to revoke entitlements and flush Redis caches.
  - Log audit event `CANCELLATION_CONFIRMED`.

#### 2. Grace Period Expiration
- **Method**: `processDueGracePeriodExpirations(LocalDateTime now)`
- **Query**: Subscriptions where `status IN ('IN_GRACE_PERIOD', 'PAST_DUE')` and `gracePeriodEndDate <= :now`
- **Actions**:
  - Re-read subscription state; verify that recovery payment has not arrived in the interim.
  - Transition status to `EXPIRED`.
  - Disable `autoRenew`.
  - Call `entitlementProvisioningService.onSubscriptionExpired(sub)` to terminate access.
  - Log lifecycle event `GRACE_PERIOD_EXPIRED`.

#### 3. Non-Renewing Subscription Expiration
- **Method**: `processDueNonRenewingExpirations(LocalDateTime now)`
- **Query**: Subscriptions where `status = 'ACTIVE'`, `autoRenew = false`, and `currentPeriodEnd <= :now`
- **Actions**:
  - Transition status to `EXPIRED`.
  - Deprovision entitlements via `entitlementProvisioningService.onSubscriptionExpired(sub)`.
  - Record audit event `EXPIRATION_PROCESSED`.

---

## 2. Grace Period Evaluation & Extension

### Grace Period Coordination with Module 18 Dunning
- When recurring renewal fails in Module 17, Module 18 creates a `PaymentRecoveryCaseEntity` and places the subscription in `IN_GRACE_PERIOD` with a `gracePeriodEndDate` (typically current timestamp + 3 to 7 days depending on plan tier).
- During `IN_GRACE_PERIOD`:
  - `SubscriptionTransitionPolicy.isEntitled(IN_GRACE_PERIOD)` is `true`.
  - Customer continues accessing their workspaces and enterprise tools.
  - Banner alerts notify customer that payment requires update.

### Super Admin Grace Period Extensions
- Super Admins can grant courtesy extensions to subscriptions in `IN_GRACE_PERIOD` or `PAST_DUE`.
- Endpoint: `POST /api/super-admin/billing/lifecycle/subscriptions/{id}/extend-grace-period`
- Request accepts either:
  - `extendDays` (e.g. 7 or 14 days added to current grace end date)
  - `newGracePeriodEndDate` (explicit timestamp)
- Updates `gracePeriodEndDate` on the subscription and logs `LifecycleEventType.GRACE_PERIOD_EXTENDED`.
- If subscription was in `PAST_DUE`, it is returned to `IN_GRACE_PERIOD`, restoring provisional access.

---

## 3. Concurrency & Restart Resilience

1. **Transactional Boundaries**: Each batch item in `processDueScheduledCancellations`, `processDueGracePeriodExpirations`, and `processDueNonRenewingExpirations` executes in its own isolated transaction boundary. If one subscription update encounters an issue, other subscriptions proceed without interruption.
2. **Crash & Restart Recovery**: Because all boundaries rely on durable timestamps in PostgreSQL (`cancellation_effective_date`, `grace_period_end_date`, `current_period_end`), if the application or worker crashes, the background scheduler automatically picks up all overdue subscriptions upon boot.
3. **Renewal Race Protection**: If a renewal worker in Module 17 advances `currentPeriodEnd` to a future date while an expiration sweep runs, the query filter `currentPeriodEnd <= :now` inherently excludes the newly renewed subscription, guaranteeing that renewed subscriptions are never expired by stale workers.
