# Module 29: Quota Enforcement & Usage Limit Evaluation Engine — Architecture

## 1. Executive Summary

Module 29 delivers HirrApp's centralized, authoritative, concurrency-safe quota evaluation and enforcement engine. It bridges the full subscription governance lifecycle:
```
Business Operation Request
    └──> Caller Authentication & Tenant Resolution (`BillingOwnershipGuard`)
          └──> Subscription Lifecycle & Eligibility Check
                └──> Feature Capability & Operational Check (Module 27)
                      └──> Subscription Entitlement Verification (Module 26)
                            └──> Quota Policy Precedence Resolution
                                  └──> Authoritative Usage + Active Reservations Sum (Module 28)
                                        └──> Concurrency-Safe Atomic Evaluation / Reservation
                                              ├──> [Allowed] Execute Business Operation & Commit Reservation
                                              └──> [Denied] Immediate Fail-Closed Rejection (HTTP 403 / 409)
```

The engine prevents all race conditions, duplicate reservations, quota overruns, and unentitled access across distributed multi-instance deployments.

---

## 2. Core Architectural Pillars

### 2.1 Backend-Authoritative Enforcement
- Quota evaluation and limit checking occur strictly on the backend. Frontend UI buttons, disable states, or banners are purely visual conveniences and are never trusted as security boundaries.
- Any request bypassing the UI to invoke underlying APIs is intercepted and evaluated against live quota ceilings.

### 2.2 Concurrency Safety & Overrun Prevention (Scenario A Protection)
- In high-concurrency environments, competing requests targeting the final unit of allowance (e.g. limit = 10, usage = 9, two concurrent requests arrive) are serialized via transactional row-level locking on the billing account (`findByIdForUpdate`).
- Active unexpired reservations (`RESERVED`) are summed with durable recorded usage (`currentUsage + activeReservations`).
- Exactly one request obtains the reservation; the other is rejected with `QuotaExceededException`. Final usage never exceeds 10.

### 2.3 Explicit Quota Semantics vs. Missing Policy
- **Numeric 0**: Allowed consumption is strictly zero units (feature is explicitly restricted).
- **-1 or Sentinel**: Explicitly unlimited quota.
- **Missing Policy**: Handled by deterministic fallback: Account Override $\to$ Plan Version Policy $\to$ Module 26 Numeric Entitlement $\to$ Default Metric Policy.

---

## 3. High-Level Component Topology

```mermaid
graph TD
    Client[Client / Business Service] -->|1. evaluate / reserve| QC[CustomerQuotaController]
    Admin[Super Admin Console] -->|Admin Ops| SAQC[SuperAdminQuotaController]
    
    QC --> QES[QuotaEvaluationService]
    SAQC --> QES
    
    QES --> BOG[BillingOwnershipGuard]
    QES --> M26[Module 26 EntitlementEvaluationService]
    QES --> M27[Module 27 UnifiedFeatureAccessService]
    QES --> M28Agg[Module 28 UsageAggregationService]
    QES --> M28Met[Module 28 UsageMeteringService]
    
    QES --> QPR[QuotaPolicyRepository]
    QES --> QRR[QuotaReservationRepository]
    QES --> BAR[BillingAccountRepository (Row Lock)]
    
    QRR --> DB[(PostgreSQL: billing_quota_reservations)]
    QPR --> DB[(PostgreSQL: billing_quota_policies)]
```
