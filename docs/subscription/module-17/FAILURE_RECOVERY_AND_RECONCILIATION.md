# FAILURE RECOVERY & RECONCILIATION

## Module 17 — HirrApp Subscription Platform

---

## 1. Failure Handling & Dunning Strategy

### 1.1 Failure Categorization
Every unsuccessful renewal attempt is categorized into:
- `INSUFFICIENT_FUNDS`: Card/account declined due to balance.
- `EXPIRED_PAYMENT_METHOD`: Card expired.
- `MANDATE_INVALID`: Recurring mandate expired or cancelled.
- `CONSENT_REVOKED`: Customer cancelled recurring authorization.
- `PROVIDER_TIMEOUT`: Gateway timed out during processing.
- `PROVIDER_DECLINED`: Generic gateway decline.
- `NETWORK_ERROR`: Connection or communication error.

### 1.2 Bounded Exponential Retries & Grace Period
- **Attempt 1 Failed**:
  - Sets `status = FAILED_RETRYABLE`.
  - Sets `nextRetryAt = now + 1 day`.
  - Transitions subscription to `IN_GRACE_PERIOD`.
  - Dispatches renewal failure email with payment update link.
- **Attempt 2 Failed**:
  - Sets `nextRetryAt = now + 2 days`.
- **Attempt 3 Failed (Max Attempts Reached)**:
  - Sets `status = FAILED_FINAL`.
  - Transitions subscription to `PAST_DUE` / `SUSPENDED`.
  - Dispatches subscription past-due notice.

---

## 2. Timeout & Ambiguous Outcome Isolation

If an HTTP connection or gateway request times out before an authoritative response is received:
- Status transitions to `OUTCOME_UNKNOWN`.
- `reconciliation_status` is marked `RECONCILIATION_REQUIRED`.
- The worker lease is unlocked so that it can be inspected.
- **Strict Invariant**: Automatic re-charging is blocked until the ambiguous state is explicitly resolved.

---

## 3. Super Admin Manual Reconciliation Actions

Super Admin can resolve ambiguous or stuck renewals via `POST /api/super-admin/billing/renewals/{id}/reconcile`:

1. `ALLOW_RETRY`:
   - Admin verifies that no charge occurred at the provider.
   - Resets status to `FAILED_RETRYABLE`, sets `nextRetryAt = now`.
2. `RESOLVE_SUCCESS`:
   - Admin verifies out-of-band payment confirmation (e.g. wire transfer or bank settlement).
   - Supplies `providerPaymentId`.
   - Transitions renewal to `COMPLETED`, advances subscription period, extends entitlements, and generates invoice.
3. `TERMINATE_FAILURE`:
   - Admin marks renewal as uncollectible.
   - Transitions renewal to `FAILED_FINAL` and subscription to `PAST_DUE`.

---

## 4. Abandoned Worker Lease Recovery

If a background worker process crashes while a renewal is in `PROCESSING`:
- The lease expires when `now > locked_until` (default lease is 5 minutes).
- `reclaimAbandonedLeases()` finds all abandoned leases, resets status to `FAILED_RETRYABLE`, and unsets `lockedBy` and `lockedUntil`, allowing healthy workers to pick up processing safely.
