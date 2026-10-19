# Module 50: Quota & Entitlement Semantics, Invariants & Security Rules

## 1. Quota & Limit Semantics

Resources within HirrApp exhibit diverse limitation models. The usage dashboard accurately models these semantics to avoid customer confusion or inaccurate billing claims:

| Limit Type | Backend Representation | Display Semantics | Example Resource |
| :--- | :--- | :--- | :--- |
| **Fixed Numeric Quota** | `unlimited = false`, `configuredLimit = 100`, `remainingAllowance = 28` | Shows "72 / 100 used (28 remaining)", 72% bar | Job Postings, AI Resume Parsing |
| **Unlimited Quota** | `unlimited = true`, `configuredLimit = null`, `remainingAllowance = null` | Shows "2,500 consumed (Unlimited)", no percentage | API Requests, Candidate Searches |
| **Quota Exhausted** | `quotaExceeded = true`, `remainingAllowance = 0`, `percentConsumed = 100.0` | Red progress bar, "Limit Reached" badge, banner alert | Job Postings at limit |
| **Quota Approaching** | `nearLimitWarning = true`, `percentConsumed >= 80.0` | Amber progress bar, "Nearing Capacity" alert | Candidate Ingestion at 85% |

### Invariant: Non-Zero Fallacy for Unlimited Quotas
Unlimited resources must **never** be presented as `0 remaining` or `100% consumed`. When `unlimited == true`, `remainingAllowance` and `percentConsumed` are explicitly set to `null` on the wire, and the UI displays an infinity symbol (&infin;) and "Unlimited" tag.

---

## 2. Feature Entitlement States & Precedence Rules

Entitlements are evaluated according to the canonical precedence established by Module 26:

1. **Subscription Lifecycle Check**:
   If the subscription is `PAST_DUE`, `EXPIRED`, or `CANCELED`, the capability access state transitions to `RESTRICTED_BY_LIFECYCLE` with a customer-safe explanation directing the user to the Payment Recovery Center.
2. **Plan Catalog Inclusion Check**:
   If the feature is not included in the plan tier, the access state is `NOT_IN_PLAN` with an upgrade recommendation.
3. **Quota Consumption Check**:
   If the feature is tied to a numeric meter that has exceeded its limit, the state transitions to `LIMIT_REACHED`.
4. **Active Quota with Limits**:
   If the feature has a positive numeric limit and remaining allowance, the state is `AVAILABLE_WITH_LIMITS`.
5. **Full Availability**:
   If the feature is enabled without restriction, the state is `AVAILABLE`.

---

## 3. Period Boundaries, Rollover & Reset Mechanics

- **No Side-Effect Invariant**: The dashboard API is strictly read-only (`@Transactional(readOnly = true)`). Accessing `/api/v1/billing/usage-dashboard/summary` never advances billing periods, resets counters, triggers invoices, or invokes rollover cron tasks.
- **Reset Derivation**: Reset dates are derived from `subscription.currentPeriodEnd` or `subscription.nextBillingDate`.
- **Rollover Transparency**: Rollover allowances from Module 30 are displayed with metric keys, granted vs. remaining quantities, and expiration dates.
- **Overage Transparency**: Overages are labeled as **estimates** based on unbilled units. Finalized charges only appear after invoice finalization in Module 48.

---

## 4. Multi-Tenant Isolation & IDOR Defense

All dashboard requests are guarded by `BillingOwnershipGuard`:
1. **Candidate Verification**: Personal users can only view billing accounts associated with their authenticated `userId`.
2. **Company Verification**: Organization administrators must belong to the target `companyId` and hold the required management role (`ROLE_RECRUITER` or `ROLE_ADMIN`).
3. **Cross-Tenant Attack Rejection**: Any attempt by Tenant B to supply Tenant A's `billingAccountId` or `companyId` immediately throws a `TenantAccessViolationException` returning HTTP 403 Forbidden.
