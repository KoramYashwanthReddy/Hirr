# Module 29: Evaluation Pipeline & Policy Precedence

## 1. 12-Step Evaluation Pipeline

Every evaluation executed by `QuotaEvaluationService.evaluateQuota()` follows a deterministic, fail-closed 12-step sequence:

1. **Request Validation**: Validates metric key presence, quantity positivity, and sanity bounds.
2. **Caller Authentication & Principal Resolution**: Resolves authenticated user identity from security context.
3. **Tenant & Billing Account Resolution**: Resolves billing account ID and ensures tenant ownership using `BillingOwnershipGuard`. Any cross-tenant attempt aborts immediately.
4. **Subscription Lifecycle Check**: Validates subscription status. `ACTIVE`, `TRIALING`, and `IN_GRACE_PERIOD` proceed. `CANCELED`, `EXPIRED`, and `PAST_DUE` yield `DENIED_SUBSCRIPTION_INACTIVE`.
5. **Operational Feature Kill-Switch Check**: Inspects Module 27 platform-level flags. If disabled operationally, returns `DENIED_FEATURE_NOT_ENTITLED`.
6. **Plan Capability Entitlement Check**: Queries Module 26 (`entitlementEvaluationService.isEntitled`). If feature is excluded from the active plan, returns `DENIED_FEATURE_NOT_ENTITLED`.
7. **Quota Policy Precedence Resolution**: Resolves policy by checking Account Override $\to$ Plan Version Policy $\to$ Entitlement Numeric Limit $\to$ Default Policy.
8. **Authoritative Period Usage Query**: Fetches durable aggregate consumption from Module 28 (`UsageAggregationService`).
9. **Active Reservation Aggregation**: Queries unexpired active reservations (`status = 'RESERVED' AND expires_at > now`).
10. **Total Effective Usage Calculation**: Computes `totalConsumed = currentUsage + activeReservations`.
11. **Capacity & Threshold Evaluation**:
    - If `unlimited`: yields `ALLOWED`.
    - If `totalConsumed + requestedQuantity > limit`: yields `DENIED_QUOTA_EXCEEDED`.
    - If `percentConsumed >= warningThreshold`: flags `nearLimitWarning = true`.
    - If policy mode is `RESERVATION` and dryRun is false without reservation key: yields `REQUIRES_RESERVATION`.
12. **Structured Response Generation**: Returns structured `QuotaEvaluationResult` with remaining allowance, percentage, and period dates.
