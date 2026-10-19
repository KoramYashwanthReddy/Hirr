# Module 28: Usage Metering & Consumption Recording Engine — Architecture

## 1. Executive Summary

Module 28 establishes HirrApp's centralized, authoritative, durable usage metering and consumption recording infrastructure. It anchors the lifecycle bridge:
```
Business Operation 
    └──> Server-Authoritative Recording 
          └──> Append-Only Usage Record Ledger (`billing_usage_records`)
                └──> Period-Aware Aggregation Engine (`UsageAggregationService`)
                      ├──> Entitlement & Quota Evaluation (Module 26)
                      └──> Customer & Super Admin Dashboards
```

The design guarantees zero loss of billable/metered events, strict idempotency to defend against network retries and worker duplicate deliveries, absolute immutability of recorded history, audited manual reversals/corrections, and strict tenant isolation.

---

## 2. Core Architectural Pillars

### 2.1 Server-Authoritative Recording
- Usage is never reported or claimed by unverified client requests.
- Operations in HirrApp (such as job postings, resume parsing, resume generation/export, AI operations, automation runs, and candidate searches) emit server-side consumption requests.
- The tenant identity (`billingAccountId`, `companyId`, `userId`) and the quantity are determined strictly from authenticated session state and trusted server domain objects.

### 2.2 Relational Source of Truth (Append-Only Ledger)
- PostgreSQL is the sole durable source of truth for financial and quota-bearing usage.
- `billing_usage_records` is an append-only ledger: existing rows are never modified or deleted to correct counting errors.
- Adjustments and reversals are recorded as dedicated ledger entries in `billing_usage_adjustments` and linked to the original record with full audit metadata.

### 2.3 Strict Idempotency Guarantees
- Every usage record requires an `idempotency_key` unique per `(billing_account_id, metric_key, idempotency_key)`.
- Replaying the identical payload (`quantity`, `resourceId`) returns the previously persisted `UsageRecordEntity` safely (idempotent replay).
- Submitting an identical idempotency key with a materially conflicting payload (different quantity or metric) raises an `IdempotencyConflictException` (HTTP 409 Conflict).

### 2.4 Separation of Concerns
- **Module 28**: Owns metric definitions, consumption event recording, ledger persistence, adjustments, and period-aware usage aggregation.
- **Module 26 (Entitlements)**: Owns subscription entitlement rules, tier limits, and quota enforcement based on aggregates supplied by Module 28.
- **Module 27 (Feature Flags & Capabilities)**: Owns binary feature gates, plan capability mappings, and rollout overrides.
- **Module 29 & 30 (Upcoming)**: Will integrate overage billing policies and advanced threshold alerts using clean service contracts exported by Module 28.

---

## 3. High-Level Component Interaction

```mermaid
graph TD
    Op[Business Operation / Service] -->|1. recordUsage(request)| UMS[UsageMeteringService]
    UMS -->|2. Validate Metric & Status| UMR[UsageMetricRepository]
    UMS -->|3. Check Idempotency Key| URRep[UsageRecordRepository]
    UMS -->|4. Resolve Billing Period| SubRep[SubscriptionRepository]
    UMS -->|5. Insert Append-Only Record| DB[(PostgreSQL)]
    
    CustUI[Customer Billing UI] -->|GET /api/v1/billing/usage| CUC[CustomerUsageController]
    AdminUI[Super Admin Console] -->|GET /api/v1/billing/admin/usage| SAUC[SuperAdminUsageController]
    
    CUC --> BOG[BillingOwnershipGuard]
    BOG --> UAS[UsageAggregationService]
    SAUC --> UAS
    SAUC --> UMS
    
    UAS -->|Aggregate JPQL (SUM, COUNT, MAX, etc.)| URRep
    UAS -->|Query Active Adjustments| UARep[UsageAdjustmentRepository]
    UAS -->|Fetch Plan Quota Limits| M26[Module 26 EntitlementService]
```

---

## 4. Multi-Tenant Security & IDOR Defenses
1. Customer endpoints enforce authenticated company and billing account ownership via `BillingOwnershipGuard.verifyBillingAccountOwnership()`.
2. Cross-tenant access attempts immediately fail with HTTP 403 Forbidden.
3. Super Admin operations (`/api/v1/billing/admin/usage/**`) require `ROLE_SUPER_ADMIN` and generate immutable audit logs for all adjustments and metric catalog mutations.
