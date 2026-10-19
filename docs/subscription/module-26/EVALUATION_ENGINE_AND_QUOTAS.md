# Module 26: Entitlement Evaluation Engine & Quota Enforcement

## 1. Evaluation Order

Every evaluation executes deterministically through the following steps:

1. **Authentication & Identity Resolution**:
   - `BillingOwnershipGuard.resolvePrincipal(auth)` verifies caller is non-anonymous.
2. **Tenant Scoping & Ownership Validation**:
   - For `billingAccountId`: Verify caller owns account (if `INDIVIDUAL`) or is an active member of `companyId` (if `COMPANY`). Platform Admins bypass tenant restriction for diagnostics.
   - For `companyId`: Verify caller is an active company member.
   - Fallback: Auto-resolve caller's primary active company membership or individual account.
   - Unauthenticated or unauthorized queries return `TENANT_ACCESS_DENIED`.
3. **Platform Definition Check**:
   - Checks `billing_entitlement_definitions`. If `isActive = false`, immediately returns `FEATURE_DISABLED_BY_PLATFORM`.
4. **Active Administrative Overrides**:
   - Query `billing_entitlement_overrides` for `status = ACTIVE` and `now BETWEEN effective_from AND effective_to`.
   - Positive overrides grant `ACTIVE_OVERRIDE_GRANTED`. Negative overrides yield `ACTIVE_OVERRIDE_DENIED`.
5. **Authoritative Subscription Resolution**:
   - Lookup active subscription in `billing_subscriptions`.
   - If missing, evaluate against free-tier catalog defaults.
6. **Subscription Lifecycle Check**:
   - Invokes `SubscriptionTransitionPolicy.isEntitled(status)`.
   - Terminal or non-entitled states return specific denial reasons (`SUBSCRIPTION_PAST_DUE`, `SUBSCRIPTION_EXPIRED`, etc.).
7. **Provisioned Plan Entitlements**:
   - Query `billing_subscription_entitlements` matching plan and plan version.
   - Boolean capabilities evaluated directly.
   - Unlimited sentinels (`-1` / `UNLIMITED`) allow any usage.
8. **Quota Comparison**:
   - If numeric feature and `currentUsage >= limit`, returns `QUOTA_EXCEEDED`.
   - Otherwise returns `ALLOWED` with `ENTITLED_BY_PLAN`.
9. **Audit Logging**:
   - Asynchronously or transactionally persists result to `billing_entitlement_evaluations`.
10. **Structured Response**:
    - Returns `EntitlementDecisionDto`.

---

## 2. Quota & Limit Enforcement APIs

Backend services protect core resources with explicit methods:
- `enforceFeatureAccess(Long billingAccountId, String featureCode)`: Throws `FeatureNotEntitledException` (HTTP 403) if feature is disabled.
- `enforceQuota(Long billingAccountId, String featureCode, long currentUsage)`: Throws `UsageLimitExceededException` (HTTP 429 / 403) if `currentUsage >= limit`.
