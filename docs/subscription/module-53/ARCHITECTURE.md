# Module 53: Revenue Metrics, MRR, ARR & Subscription Analytics Engine — Architecture

## 1. Executive Summary

Module 53 implements a production-grade, financial-standard subscription revenue analytics engine inside HirrApp. The system derives authoritative recurring revenue metrics directly from active subscription contract commitments, applying strict monthly normalization, explicit currency isolation, lifecycle eligibility rules, durable snapshot persistence, and an enterprise Super Admin analytics console.

---

## 2. Architectural Boundaries & Domain Separation

The analytics platform maintains strict separation between recurring subscription run-rate commitments and cash-basis accounting:

| Concern | Source of Truth | Engine / Module | Purpose |
|---|---|---|---|
| **Subscription Run-Rate (MRR/ARR)** | `billing_subscriptions`, `billing_subscription_plans` | **Module 53: Subscription Revenue Analytics** | Contractual recurring revenue run-rate normalized to monthly and annual equivalents. |
| **Cash Invoiced & Collected** | `billing_invoices`, `billing_payment_transactions` | Module 08 / Module 28 | Cash received, tax liabilities, payment verification, and gross receipts. |
| **Catalog Price Definitions** | `billing_subscription_plans`, `billing_plan_versions` | Module 04 / Module 52 | Commercial catalog and publishing pipeline. |
| **Historical Snapshots** | `billing_revenue_snapshots` | Module 53 Persistence | Point-in-time immutable audit records for trend analysis and executive reporting. |

---

## 3. High-Level System Architecture

```mermaid
graph TD
    A[Super Admin UI / Dashboard] -->|HTTP / JSON| B[SuperAdminRevenueAnalyticsController]
    B --> C[SubscriptionRevenueAnalyticsService]
    
    C -->|Read Active Subscriptions| D[(billing_subscriptions)]
    C -->|Read Plan Metadata| E[(billing_subscription_plans)]
    C -->|Persist & Query Snapshots| F[(billing_revenue_snapshots)]
    C -->|Audit Logging| G[BillingAuditTrailService]
    
    subgraph Calculation Engine
        C --> H[Monthly Normalization Engine]
        C --> I[Currency Isolation Filter]
        C --> J[Revenue Movement Classifier]
        C --> K[ARPA / ARPS Calculator]
    end
```

---

## 4. Key Architectural Guarantees

1. **Deterministic Financial Math**: All currency calculations are executed using `java.math.BigDecimal` with `scale = 2` and `RoundingMode.HALF_UP`. Zero floating-point math is allowed in the revenue pipeline.
2. **Currency Isolation**: Subscriptions denominated in INR, USD, EUR, and GBP are never mixed or aggregated into a single figure without an auditable conversion rate. Per-currency executive summaries and breakdowns are provided natively.
3. **Fail-Safe Server-Side Aggregation**: All metrics, interval breakdowns, plan summaries, and drill-downs are aggregated server-side with database pagination (`PageRequest`), ensuring unbounded datasets never crash client browsers.
4. **Separation of Duties & Role-Based Access Control**: Global revenue analytics endpoints are protected by Spring Security (`hasAnyRole('ADMIN', 'SUPER_ADMIN')`). Non-admin users cannot access platform financial metrics.
5. **Audit Trail Accountability**: All administrative operations—including metric snapshot generation and CSV data exports—are immutably logged via `BillingAuditTrailService`.
