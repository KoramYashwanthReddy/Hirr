# HirrApp Subscription Platform — Module 03: Lifecycle Rules & Timestamp Integrity

## 1. Lifecycle Operations

Lifecycle operations in HirrApp are processed exclusively through [`SubscriptionLifecycleService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/SubscriptionLifecycleService.java). Each operation adheres to strict domain invariants, sets authoritative server-side timestamps, updates audit logs, and emits domain events.

---

## 2. Detailed Lifecycle Operations and Timestamp Behavior

### A. Activation (`activate`)
* **Applicable From:** `INCOMPLETE`, `TRIALING`, `CANCEL_SCHEDULED`, `IN_GRACE_PERIOD`, `PAST_DUE`
* **Pre-conditions:**
  * Authoritative payment confirmation (`paymentId` or verified provider transaction), or admin override reason.
  * Plan must be active.
* **Timestamp Updates:**
  * `currentPeriodStart`: Set to `activationTime` (if not already set or if new period).
  * `currentPeriodEnd`: Set to `currentPeriodStart.plus(plan.billingPeriod)`.
  * `updatedAt`: Set to `LocalDateTime.now()`.
  * Clears cancellation flags (`cancelAtPeriodEnd = false`, `cancelReason = null`).
* **Domain Events:** Emits [`SubscriptionActivatedEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/event/SubscriptionActivatedEvent.java).

---

### B. Cancellation (`cancel`)
* **Immediate Cancellation (`immediate = true`):**
  * **Resulting Status:** `CANCELED` (terminal).
  * **Timestamp Updates:**
    * `canceledAt`: Set to `LocalDateTime.now()`.
    * `cancelAtPeriodEnd`: Set to `false`.
    * `cancelReason`: Stored accurately.
    * `updatedAt`: Set to `LocalDateTime.now()`.
  * **Entitlements:** Revoked immediately.
  * **Domain Events:** Emits [`SubscriptionCanceledEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/event/SubscriptionCanceledEvent.java).
* **Scheduled Cancellation (`immediate = false`):**
  * **Resulting Status:** `CANCEL_SCHEDULED`.
  * **Timestamp Updates:**
    * `canceledAt`: Remains `null` (not yet terminated).
    * `cancelAtPeriodEnd`: Set to `true`.
    * `cancelReason`: Stored accurately.
    * `currentPeriodEnd`: Preserved (entitlements remain active until this timestamp).
    * `updatedAt`: Set to `LocalDateTime.now()`.
  * **Entitlements:** Retained until period expiration.

---

### C. Revocation of Cancellation (`revokeCancellation`)
* **Applicable From:** `CANCEL_SCHEDULED`
* **Pre-conditions:** Subscription has not passed `currentPeriodEnd`.
* **Resulting Status:** `ACTIVE`.
* **Timestamp Updates:**
  * `cancelAtPeriodEnd`: Reverted to `false`.
  * `cancelReason`: Cleared.
  * `updatedAt`: Set to `LocalDateTime.now()`.
* **Behavior:** Restores automated renewal eligibility.

---

### D. Renewal (`renew`)
* **Applicable From:** `ACTIVE`, `IN_GRACE_PERIOD`
* **Pre-conditions:** Payment confirmed, subscription not scheduled for cancellation.
* **Timestamp Updates:**
  * `currentPeriodStart`: Updated to previous `currentPeriodEnd`.
  * `currentPeriodEnd`: Extended by plan billing interval.
  * `updatedAt`: Set to `LocalDateTime.now()`.
* **Domain Events:** Emits [`SubscriptionRenewedEvent`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/domain/event/SubscriptionRenewedEvent.java).

---

### E. Payment Failure & Dunning (`handlePaymentFailure`)
* **Applicable From:** `ACTIVE`, `IN_GRACE_PERIOD`
* **Behavior:**
  * If within grace period window (default: configured days): Transitions to `IN_GRACE_PERIOD`. Paid access is preserved during the grace period.
  * If grace period has lapsed: Transitions to `PAST_DUE`. Paid access is restricted.
* **Timestamp Updates:**
  * `updatedAt`: Set to `LocalDateTime.now()`.

---

### F. Expiration (`expire`)
* **Applicable From:** `ACTIVE`, `CANCEL_SCHEDULED`, `IN_GRACE_PERIOD`, `PAST_DUE`, `TRIALING`
* **Pre-conditions:** `currentPeriodEnd` or `trialEndsAt` is in the past.
* **Resulting Status:** `EXPIRED` (terminal).
* **Timestamp Updates:**
  * `updatedAt`: Set to `LocalDateTime.now()`.
* **Entitlements:** Revoked immediately.

---

### G. Suspension & Unsuspension (`suspend` / `unsuspend`)
* **Suspension:** Transitions any non-terminal state to `SUSPENDED`.
* **Unsuspension:** Restores subscription to `ACTIVE` (or `PAST_DUE` if overdue).
* **Audit:** Records the administrator or security actor identity and reason.
