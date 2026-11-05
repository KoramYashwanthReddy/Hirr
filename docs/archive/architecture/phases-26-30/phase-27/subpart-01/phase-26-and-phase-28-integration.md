# HirrApp Module 27 — Module 26 & Module 28 Service Integration

## 1. Upstream Integration with Module 26 (Subscription Service)

Module 26 is the authoritative owner of the subscription lifecycle. Module 27 interfaces with Module 26 through explicit contracts without duplicating state machines or subscription persistence:

```mermaid
sequenceDiagram
    autonumber
    participant SubSvc as Module 26: Subscription Service
    participant Outbox as Module 13/26: Transactional Outbox
    participant EvalSvc as Module 27: Entitlement Evaluation Service
    participant Cache as Redis Entitlement Cache

    Note over SubSvc,EvalSvc: Subscription Lifecycle State Changes
    SubSvc->>Outbox: Emit SubscriptionRenewedEvent / SubscriptionCanceledEvent
    SubSvc->>EvalSvc: invalidateTenantCache(companyId)
    EvalSvc->>Cache: DEL recruitment:entitlements:tenant:{companyId}
    
    Note over EvalSvc,SubSvc: Live Entitlement Evaluation
    EvalSvc->>SubSvc: Query SubscriptionEntity by companyId
    SubSvc-->>EvalSvc: Return [status: ACTIVE, planId: 20, planVersionId: 2, currentPeriodEnd: ...]
    EvalSvc->>EvalSvc: Check expiration & status validity
    EvalSvc->>Cache: Cache evaluated entitlements with 5-min TTL
```

### Clean Boundary Protections:
* Module 27 **does not** create, update, or cancel subscriptions.
* Module 27 **does not** process Stripe/Razorpay billing webhooks or issue invoices.
* Module 27 reads the subscription state (`ACTIVE`, `CANCEL_SCHEDULED`, `PAST_DUE`, `EXPIRED`) to determine the boolean `isEntitled` and maps the tenant to the appropriate plan and version.

---

## 2. Downstream Integration with Module 28 (Entitlement Enforcement)

Module 28 is the upcoming runtime enforcement layer. Module 27 provides all necessary structural foundations so Module 28 can operate with high throughput and concurrency safety:

```mermaid
flowchart LR
    subgraph Client["Recruiter / Candidate Client"]
        REQ["API Request: POST /api/v1/interviews/schedule"]
    end

    subgraph Module28["Module 28: Enforcement Layer"]
        FILTER["EntitlementEnforcementFilter"]
        COUNTER["Redis Sliding Window / Atomic Counters"]
    end

    subgraph Module27["Module 27: Contract Layer"]
        EVAL["RecruitmentEntitlementEvaluationService"]
    end

    REQ --> FILTER
    FILTER -->|"1. Fetch Entitlement Contract"| EVAL
    EVAL -->|"2. Return: INTERVIEW_SCHEDULING: {enabled: true, limit: 50}"| FILTER
    FILTER -->|"3. Atomic INCR: tenant:500:usage:interviews"| COUNTER
    COUNTER -->|"4. Check: currentUsage (42) <= limit (50)"| FILTER
    FILTER -->|"5. Allow Request Execution"| REQ
```

### Module 28 Handoff Contract:
1. **Machine-Readable Metadata:** Module 27's contract provides `type`, `numericLimit`, `isUnlimited`, and `configJson` per feature. Module 28 reads these properties without needing complex domain parsing.
2. **Deterministic Defaults:** When a tenant has no subscription, Module 27 delivers a deterministic `FREE` tier fallback with `isEntitled: false`. Module 28 simply reads the baseline limits without needing special unauthenticated routing rules.
3. **Usage Metric Key Binding:** Every metered feature in Module 27 references a canonical `usageMetricKey` (e.g., `candidate.interviews.scheduled`), allowing Module 28 to increment the matching distributed Redis counter.

