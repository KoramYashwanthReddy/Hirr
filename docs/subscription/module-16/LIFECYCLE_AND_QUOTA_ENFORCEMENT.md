# LIFECYCLE & QUOTA ENFORCEMENT

## Module 16 — HirrApp Subscription Platform

---

## 1. Lifecycle Events & Entitlement Transitions

| Event | Trigger | Entitlement Behavior |
| :--- | :--- | :--- |
| **Activation** | `onSubscriptionActivated` | Derives plan version features, writes rows to `billing_subscription_entitlements` with status `ACTIVE`. |
| **Renewal** | `onSubscriptionRenewed` | Extends `effectiveTo` timestamp on all existing active entitlements to match `newPeriodEnd`. Does not duplicate records. |
| **Upgrade / Downgrade** | `onSubscriptionUpgradedOrDowngraded` | Updates `planId` and `planVersionId`, re-derives specifications, and upserts entitlements. |
| **Cancellation (Immediate)** | `onSubscriptionCancelled(immediate=true)` | Sets status to `REVOKED` and `effectiveTo = now()`. Features are immediately inaccessible. |
| **Cancellation (Period End)** | `onSubscriptionCancelled(immediate=false)` | Preserves entitlements with status `ACTIVE` until `effectiveTo` (billing period end). |
| **Expiration** | `onSubscriptionExpired` | Sets status to `EXPIRED` and `effectiveTo = now()`. |

---

## 2. Backend Enforcement APIs

All runtime access and limit checks pass through `EntitlementEvaluationService`:

### 2.1 Boolean Feature Gating: `enforceFeatureAccess`
```java
entitlementEvaluationService.enforceFeatureAccess(billingAccountId, "AI_MATCHING");
```
- If account lacks capability or entitlement is expired/revoked: throws `FeatureNotEntitledException` (HTTP 403 Forbidden).

### 2.2 Numeric Quota Gating: `enforceQuota`
```java
entitlementEvaluationService.enforceQuota(billingAccountId, "JOB_POSTINGS", currentActiveJobCount);
```
- Retrieves limit (taking into account overrides or plan entitlements).
- If limit is `-1L` (`UNLIMITED`), check passes unconditionally.
- If `currentActiveJobCount >= limit`: throws `UsageLimitExceededException` (HTTP 400 Bad Request).

---

## 3. Reconciliation & Recovery

If any network or database glitch causes a subscription to be activated without its entitlements being populated:
- Super Admin can trigger manual subscription re-provisioning: `POST /api/super-admin/billing/entitlements/subscriptions/{subId}/reprovision`.
- Super Admin can trigger system-wide sweep: `POST /api/super-admin/billing/entitlements/reconciliation/execute`.
- Sweep scans all `ACTIVE` subscriptions, detects any with zero active entitlements, and re-provisions them idempotently under operation reference `RECONCILIATION_SWEEP`.
