# MODULE 27: COMPOSITE EVALUATION & FEATURE DEPENDENCIES

## 1. Unified Access Engine (`UnifiedFeatureAccessService`)

The unified evaluation pipeline synthesizes all enterprise boundaries:

```java
CompositeFeatureDecisionDto evaluateAccess(
    String featureKey,
    Long userId,
    Long companyId,
    Long billingAccountId,
    Long currentUsage,
    Authentication auth
);
```

### 1.1 Decision Model (`CompositeFeatureDecisionDto`)
* `featureKey`: Feature identifier under evaluation.
* `decision`: `"ALLOWED"` or `"DENIED"`.
* `denialCategory`:
  - `NONE`: Access authorized.
  - `USER_PERMISSION`: Unauthenticated or tenant violation.
  - `OPERATIONAL_FLAG`: Flag disabled or emergency kill switch active.
  - `DEPENDENCY_UNMET`: Prerequisite feature disabled or missing from plan.
  - `PLAN_CAPABILITY`: Feature not included in subscription plan.
  - `SUBSCRIPTION_ENTITLEMENT`: Subscription inactive, canceled, or expired.
  - `QUOTA_LIMIT`: Metered usage limit reached.
* `operationalFlagEnabled`: Boolean flag indicator.
* `planCapabilityIncluded`: Plan capability indicator.
* `subscriptionEntitled`: Subscription entitlement indicator.
* `userAuthorized`: Tenant and role authorization indicator.
* `effectiveLimit` / `currentUsage`: Quota tracking details.

---

## 2. Feature Dependencies & Directed Acyclic Graph (DAG)

Feature prerequisites are stored in `billing_feature_dependencies`:
* `feature_code`: Dependent feature.
* `depends_on_feature_code`: Prerequisite feature.
* `dependency_type`: `REQUIRED`, `OPTIONAL`, `CONFLICTS_WITH`.
* `is_active`: Status flag.

### 2.1 Cycle Prevention
`PlanCapabilityServiceImpl.addDependency(...)` conducts a breadth-first search (BFS) graph traversal to detect cycles:
* If $A$ depends on $B$, the system verifies that $B$ cannot reach $A$ through any active outgoing dependency chain.
* If a cycle is detected, the transaction aborts and throws `BadRequestException("Cyclic dependency detected: adding 'A -> B' would create an illegal circular dependency.")`.
* Self-dependencies ($A \to A$) are rejected immediately.

### 2.2 Cascading Evaluation
When evaluating feature $A$:
1. Operational availability of all active prerequisites $B_i$ is verified.
2. Subscription entitlement of all active prerequisites $B_i$ is verified against the billing account.
3. If any prerequisite is disabled or unentitled, the evaluation fails closed with `DEPENDENCY_UNMET`.
