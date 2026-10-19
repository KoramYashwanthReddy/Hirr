# MODULE 27: FEATURE FLAGS & PLAN CAPABILITY REGISTRY — ARCHITECTURE

## 1. Executive Summary

Module 27 establishes HirrApp's centralized, version-aware **Feature Flags & Plan Capability Registry**. It reconciles five distinct enterprise concerns without collapsing them into a single boolean:

```
                    ┌────────────────────────────────────────────────────────┐
                    │               Operational Access Decision              │
                    └────────────────────────────────────────────────────────┘
                                                ▲
         ┌──────────────────┬───────────────────┼───────────────────┬──────────────────┐
         │                  │                   │                   │                  │
┌─────────────────┐ ┌───────────────┐ ┌───────────────────┐ ┌───────────────┐ ┌────────────────┐
│   1. Feature    │ │ 2. Feature    │ │ 3. Feature        │ │ 4. Plan       │ │ 5. User        │
│   Definition    │ │    Flag       │ │    Dependencies   │ │ Capability &  │ │ Authorization  │
│   (Catalog)     │ │ (Operational) │ │ (Graph & Cycles)  │ │ Entitlement   │ │ (RBAC & Tenant)│
└─────────────────┘ └───────────────┘ └───────────────────┘ └───────────────┘ └────────────────┘
```

1. **Feature Definition**: What capability exists in HirrApp (`feature_code`, `feature_name`, `value_type`, `category`).
2. **Feature Flag**: Whether the capability is operationally enabled in an environment, tenant override, rollout bucket, or halted by a kill switch.
3. **Feature Dependencies**: Directed prerequisite relationships (`billing_feature_dependencies`) with cycle detection and fail-closed evaluation.
4. **Plan Capability & Subscription Entitlement**: Whether the customer's plan version explicitly includes the capability (`billing_plan_capabilities`) and whether their active subscription is entitled per Module 26 (`EntitlementEvaluationService`).
5. **User Authorization & Tenant Isolation**: Role-based access and strict tenant isolation verified by `BillingOwnershipGuard`.

---

## 2. Five-Dimensional Access Pipeline

```mermaid
flowchart TD
    Req[Incoming Request / Feature Check] --> Step1{1. Authenticated & Tenant Match?}
    Step1 -- No --> DenyAuth[DENIED: USER_PERMISSION]
    Step1 -- Yes --> Step2{2. Operational Flag Enabled?}
    Step2 -- No / Kill Switch --> DenyFlag[DENIED: OPERATIONAL_FLAG]
    Step2 -- Yes --> Step3{3. Prerequisite Dependencies Met?}
    Step3 -- No --> DenyDep[DENIED: DEPENDENCY_UNMET]
    Step3 -- Yes --> Step4{4. Subscription Entitled & Plan Included?}
    Step4 -- Excluded --> DenyPlan[DENIED: PLAN_CAPABILITY]
    Step4 -- Inactive / Expired --> DenySub[DENIED: SUBSCRIPTION_ENTITLEMENT]
    Step4 -- Limit Reached --> DenyQuota[DENIED: QUOTA_LIMIT]
    Step4 -- Active & Entitled --> Allow[ALLOWED: ACCESS_GRANTED]
```

### Invariant Rules
1. **Never bypass subscription entitlements**: A feature flag enabled globally (`true`) never grants access to an unentitled customer.
2. **Never bypass operational shutdown**: A customer with an active Enterprise subscription cannot access a feature that has been emergency-disabled or operationally turned off.
3. **Never bypass tenant isolation**: Tenant A cannot access, evaluate, or alter configuration scoped to Tenant B.
4. **Plan version immutability**: Published plan versions cannot have their capability mappings altered; changes require a new draft plan version.
5. **Acyclic dependencies**: Dependency cycles ($A \to B \to A$) are strictly prevented at registration time.
