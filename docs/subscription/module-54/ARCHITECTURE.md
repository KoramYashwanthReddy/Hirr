# Module 54: Churn, Retention, Renewal & Cohort Analytics Engine
## System Architecture & Component Design

---

### 1. Executive Overview

Module 54 implements an enterprise-grade analytics engine inside HirrApp dedicated to customer retention, subscription churn, recurring renewal performance, and monthly acquisition cohort behavior. Built on top of authoritative billing and subscription lifecycle records, Module 54 ensures high-precision calculations, zero-denominator safeguards, multi-subscription customer account protection, unobserved future cohort period handling, durable snapshot persistence, and an enterprise Super Admin console.

```
       +--------------------------------------------------------------+
       |             Authoritative Billing & Lifecycle Sources        |
       |  - SubscriptionEntity (ACTIVE, CANCEL_SCHEDULED, CANCELED..) |
       |  - BillingAccountEntity & Company Seats                      |
       |  - PaymentTransactionEntity (RECURRING, RENEWAL, RECOVERY)   |
       |  - Module 53 SubscriptionRevenueAnalyticsService             |
       +-------------------------------+------------------------------+
                                       |
                                       v
       +--------------------------------------------------------------+
       |          SubscriptionRetentionAnalyticsService (Core)        |
       |  - Customer vs Subscription Churn Separation                 |
       |  - Multi-Subscription Customer Account Protection Rule       |
       |  - Renewal Outcome Classification (Success/Failure/Recovery) |
       |  - Trial Conversion & Reactivation Rate Calculators          |
       |  - Cohort Matrix Engine (Month 0 to Month 6+, Null Futures)  |
       |  - Segment & Plan Dimensional Breakdowns                     |
       +-------------------------------+------------------------------+
                                       |
              +------------------------+------------------------+
              |                                                 |
              v                                                 v
+-------------------------------+             +-------------------------------+
|   Snapshot Persistence & DB   |             |   Super Admin REST Endpoints  |
| - billing_retention_snapshots |             | - /api/super-admin/billing/   |
| - Composite Unique Constraint |             |   retention/**                |
| - Deduplication & Backfill    |             | - Paginated Drill-down & CSV  |
+-------------------------------+             +---------------+---------------+
                                                              |
                                                              v
                                              +-------------------------------+
                                              |    Super Admin Retention UI   |
                                              | - Executive KPI Metric Cards  |
                                              | - Cohort Heatmap Matrix Table |
                                              | - Renewal Performance Cards   |
                                              | - Breakdown Tables & Drilldown|
                                              +-------------------------------+
```

---

### 2. Core Architectural Pillars

1. **Strict Metric Separation**:
   - Customer churn/retention and subscription churn/retention are calculated separately with explicit denominators and never mixed into ambiguous blended figures.
2. **Multi-Subscription Customer Account Protection**:
   - In B2B SaaS, an organization or individual billing account may own multiple concurrent subscriptions (e.g. core platform + add-ons or multiple teams). An account is only classified as churned if *all* qualifying subscriptions on the account have terminated.
3. **Deterministic Cohort Analytics**:
   - Monthly acquisition cohorts establish an immutable Month 0 baseline (100.0%) from first paid activation timestamps. Future or incomplete months are cleanly represented as unobserved (`null`), preventing misleading 0.0% artifacts in historical dashboards.
4. **Renewal Outcome Categorization**:
   - Evaluates authoritative payment transactions (`RECURRING` and `RENEWAL`), distinguishing between finalized successes, finalized failures, payment recoveries, and unresolved provider states. Retry attempts are prevented from artificially inflating renewal occurrence denominators.
5. **Direct Integration with Module 53 Revenue Engine**:
   - Churned MRR, gross revenue churn rate, and Net Revenue Retention (NRR) directly invoke `SubscriptionRevenueAnalyticsService.normalizeToMonthly()` ensuring absolute financial consistency across cards, breakdowns, and exports.
6. **Audit & Role-Based Access Control**:
   - All management endpoints enforce `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`, and snapshot generations or CSV exports produce immutable audit trail entries in `BillingAuditTrailService`.
