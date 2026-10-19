# Module 35: Centralized Subscription Override Evaluation Engine

## 1. Engine Objective

The Centralized Override Evaluation Engine (`SubscriptionOverrideEvaluationService`) provides an authoritative single source of truth for resolving effective subscription behavior, capability grants, resource limits, and grace period extensions across all tenant-facing operations.

By centralizing evaluation, the platform prevents dispersed, ad-hoc, or inconsistent override checks across controllers and frontends.

---

## 2. Precedence Hierarchy & Conflict Resolution

When evaluating effective values for a given tenant:

1. **Active Approved Subscription Exception (Priority 1 — Highest)**:
   - Must be in status `ACTIVE`.
   - Current server timestamp `now` must fall strictly within `[effectiveFrom, effectiveTo]`.
   - Matches target `companyId` (and optionally `subscriptionId`).
2. **Active Enterprise Contract Terms (Priority 2)**:
   - Active contract version committed seats, SLA terms, custom billing schedules.
3. **Organization-Level Dedicated Overrides (Priority 3)**:
   - Customized company seat limits (`CompanySeatPolicyEntity.customSeatLimit`).
4. **Base Catalog Subscription Plan Defaults (Priority 4 — Lowest)**:
   - Standard catalog quotas and plan limits (`SubscriptionPlanEntity`).

---

## 3. Strict Financial & Security Invariants

### 3.1 Non-Overridable Protections
No subscription exception can bypass:
1. **Authentication & Tenant Isolation**: User identities and organization boundaries are verified via server-side JWT and `BillingOwnershipGuard`.
2. **Payment Verification & Invoicing**:
   - An approved grace period extension grants authorized access while preserving delinquent `paymentStatus` (e.g. `PAST_DUE`).
   - It **never** marks an unpaid invoice as `PAID`.
   - It **never** fabricates a transaction reference or payment webhook payload.
3. **Immutable Finalized Invoices**: Historical and finalized tax invoices cannot be altered by an exception.
4. **Member Authorization**: A seat limit increase does not bypass user invitation, authentication, or organization membership verification.

---

## 4. Conflict Resolution Rules

When multiple active exceptions target the same tenant or resource:
1. **Capacity & Quota**: The highest authorized limit is resolved (`max(effective, requested)`).
2. **Grace Period**: The latest approved date is resolved (`max(standardGracePeriodEnd, requestedDateValue)`).
3. **Feature Grants**: If any active approved grant exists for `featureCode`, access is evaluated as `true`.
4. **Deterministic Precedence**: Sorting guarantees deterministic resolution independent of database query ordering or Redis cache key arrival.
