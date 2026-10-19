# Module 52: Commercial Safety, Pricing Immutability & Existing Subscription Protection

## 1. The Critical Commercial Scenario (₹999 &rarr; ₹1,499)

Consider a scenario where the currently published plan version costs ₹999 per month.
An administrator prepares and validates a new version priced at ₹1,499 per month.

### System Invariants Enforced by Module 52:

1. **Draft Context Isolation:**
   - The proposed ₹1,499 rate exists exclusively in the draft version entity (`billing_plan_versions`).
   - The public catalog query (`/api/v1/plans`) continues to resolve strictly ₹999.
   - Public checkout initialization (`/api/v1/checkout/session`) cannot reference or purchase the unpublished ₹1,499 draft.

2. **Authoritative Publication:**
   - When the authorized Super Admin publishes the new version (immediately or upon reaching the scheduled timestamp):
     - The parent plan entity's commercial mirror is updated: `plan.setActiveVersionId(v2.getId())`, `plan.setPrice(1499.00)`.
     - Version 1's status transitions to `SUPERSEDED` or `RETIRED`.
     - Redis cache generation token is bumped via `subscriptionCacheService.invalidateCatalog(...)`.

3. **Existing Subscription Preservation (Anti-Repricing Guarantee):**
   - Active customer subscriptions reference `subscription.currentPrice = 999.00` and `subscription.planVersionId = 10L`.
   - Publishing version 2 does **NOT** update existing subscription records. Existing customers continue to renew at their contractual ₹999 rate unless an explicit, policy-authorized migration or consent workflow is applied.
   - Historical invoices, payments, and credit ledgers remain completely untouched and immutable.

4. **Failure Safety:**
   - If a publication transaction encounters a concurrency conflict or database constraint failure, the transaction rolls back cleanly.
   - The catalog continues to serve the canonical version 1 (₹999) with zero intermediate or corrupt states.
