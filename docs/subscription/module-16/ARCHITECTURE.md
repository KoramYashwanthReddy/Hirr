# MODULE 16 ARCHITECTURE

## Subscription Activation & Entitlement Provisioning Engine

---

## 1. Executive Summary

Module 16 establishes the bridge between verified financial operations and runtime application access. It guarantees that:
1. **Verified Payment Required**: No subscription can be activated without cryptographically verified payment receipts (or authorized zero-cost checkouts).
2. **Authoritative Plan Derivation**: Entitlements are deterministically computed from published plan versions and plans, never client claims.
3. **Idempotent Provisioning**: Replays and retries converge to the identical entitlement set without duplicate database grants.
4. **Deterministic Precedence**: Active administrative overrides supersede base plan limits; expired overrides silently drop back to plan baselines.
5. **Backend Enforcement**: Feature availability and quota limits (`JOB_POSTINGS`, `RECRUITER_SEATS`, `RESUME_EXPORTS`, `AI_MATCHING`, etc.) are actively evaluated and guarded at the service/controller layer.

---

## 2. High-Level Architecture Diagram

```
                 +---------------------------------------------+
                 | Verified Business Event                     |
                 | - Webhook Ingestion (Module 14)             |
                 | - Payment Verification (Module 13)          |
                 | - Zero-Cost Checkout Fulfill (Module 12)    |
                 +---------------------------------------------+
                                       |
                                       v
                 +---------------------------------------------+
                 | SubscriptionActivationService               |
                 | - Validate Billing Account Ownership        |
                 | - Validate Currency & Authoritative Amount  |
                 | - Assert Cryptographic Verification Proof   |
                 | - Idempotency Guard (Module 15)             |
                 +---------------------------------------------+
                                       |
                                       v
                 +---------------------------------------------+
                 | SubscriptionLifecycleService                |
                 | - State Transition (PENDING -> ACTIVE)      |
                 | - Period Boundaries (startDate, renewalDate)|
                 +---------------------------------------------+
                                       |
                                       v
                 +---------------------------------------------+
                 | EntitlementProvisioningService              |
                 | - Resolve Plan & Plan Version JSON Specs    |
                 | - Derive Boolean & Numeric Entitlements     |
                 | - Upsert 'billing_subscription_entitlements'|
                 |   (Enforced by uq_sub_entitlement_feature)  |
                 +---------------------------------------------+
                                       |
                     +-----------------+-----------------+
                     |                                   |
                     v                                   v
+------------------------------------+  +------------------------------------+
| EntitlementEvaluationService       |  | Super Admin & Customer UI          |
| - hasCapability(featureCode)       |  | - Customer: /api/v1/billing/...    |
| - getNumericLimit(featureCode)     |  | - Admin: Inspection, Overrides,    |
| - enforceFeatureAccess(...)        |  |   Reconciliation sweeps            |
| - enforceQuota(featureCode, count) |  +------------------------------------+
+------------------------------------+
```

---

## 3. Core Components

### 3.1 SubscriptionActivationService
- Orchestrates fail-closed activation pre-checks:
  - Account existence and active status.
  - Payment transaction verification proof (`VERIFIED_SUCCESS`).
  - Strict matching of `amount` and `currency` against authoritative order snapshot.
  - Account ownership verification (`tx.billingAccountId == cmd.billingAccountId`).
  - Re-activates or replays existing active subscriptions idempotently.

### 3.2 EntitlementProvisioningService
- Computes baseline capabilities and numeric limits from:
  - `SubscriptionPlanEntity` (`featureLimitsJson`, `featuresJson`).
  - `PlanVersionEntity` (`featureLimitsJson`, `featuresJson`).
- Implements lifecycle hooks:
  - `onSubscriptionActivated`: Provisions initial entitlement set.
  - `onSubscriptionRenewed`: Extends `effectiveTo` period boundaries.
  - `onSubscriptionUpgradedOrDowngraded`: Re-evaluates plan features and updates active records.
  - `onSubscriptionCancelled`: Immediate (`REVOKED`) or scheduled (kept active until `effectiveTo`).
  - `onSubscriptionExpired`: Sets status to `EXPIRED`.
- Reconciles orphaned or missing entitlements via background/admin batch sweeps.

### 3.3 EntitlementEvaluationService
- Provides runtime access control:
  - Resolves active administrative overrides first (precedence: `ADMIN_OVERRIDE` > `PLAN`).
  - Checks expiration dates and entitlement status (`ACTIVE`).
  - Throws `FeatureNotEntitledException` (HTTP 403 Forbidden) when boolean capabilities are missing or inactive.
  - Throws `UsageLimitExceededException` (HTTP 429 / 400) when numeric consumption exceeds granted limit.
