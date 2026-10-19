# Module 50: Subscription Usage, Entitlements & Quota Dashboard Architecture

## 1. Executive Summary & Objective

Module 50 delivers a unified customer-facing dashboard where authenticated HirrApp candidates and organization administrators can monitor:
- Their active subscription plan, billing period, and next renewal schedule.
- Real-time consumption of metered resources (job postings, candidate profile searches, API calls, AI parsing).
- Server-authoritative quotas, limits, remaining allowances, and usage percentages.
- Exact usage period boundaries, scheduled reset dates, and active rollover balances.
- Feature capability entitlements matrix with customer-safe access states.
- Historical usage trends over configurable time windows (7d, 30d, 90d) visualized via pure SVG charts without external library bloat.
- Organization seat utilization, allocated seats, available seats, and pending invitations.
- Dynamic alerts for quota thresholds, recovery grace periods, and seat saturation.

Crucially, the dashboard is strictly a **read and presentation layer**. It does **not** recalculate financial charges, override entitlements, or trigger resets on page load. All business enforcement remains isolated within server-side domain services.

---

## 2. Integrated Architecture & Domain Topology

```mermaid
graph TD
    Client["Browser UI (/app/user/usage/)"] -->|GET /summary, /trends, /features| Controller["CustomerUsageDashboardController"]
    Controller --> SecurityGuard["BillingOwnershipGuard (assertCanAccessBillingAccount)"]
    SecurityGuard --> DashboardService["SubscriptionUsageDashboardService"]

    subgraph "Authoritative Domain Services"
        DashboardService --> SubRepo["SubscriptionRepository"]
        DashboardService --> QuotaService["QuotaEvaluationService (Module 29)"]
        DashboardService --> EntitlementService["EntitlementEvaluationService (Module 26)"]
        DashboardService --> MeteringService["UsageMeteringService (Module 28)"]
        DashboardService --> PeriodSummaryService["UsagePeriodSummaryService (Module 30)"]
        DashboardService --> RolloverService["UsageRolloverService (Module 30)"]
        DashboardService --> OverageService["OverageCalculationService (Module 30)"]
        DashboardService --> SeatService["CompanySeatService (Module 32)"]
        DashboardService --> RecoveryService["PaymentRecoveryService (Module 49)"]
    end
```

---

## 3. Component Breakdown

### 3.1 DTO Layer (`com.hyrrapp.modules.billing.dto.dashboard`)
- `UsageDashboardSummaryDto`: The master payload bundling subscription, quotas, features, seats, rollovers, overages, alerts, and metadata.
- `DashboardSubscriptionDto`: Safe subscription metadata (plan name, code, tier, status, period dates, grace period, payment recovery case ref).
- `DashboardQuotaMetricDto`: Authoritative quota counters with unlimited support (`unlimited`, `configuredLimit`, `remainingAllowance`, `percentConsumed`).
- `DashboardFeatureAccessDto`: Capability states (`AVAILABLE`, `AVAILABLE_WITH_LIMITS`, `LIMIT_REACHED`, `NOT_IN_PLAN`, `RESTRICTED_BY_LIFECYCLE`).
- `DashboardUsageAlertDto`: Actionable banners (`QUOTA_EXCEEDED`, `QUOTA_APPROACHING`, `PAYMENT_RECOVERY_ACTIVE`, `SEATS_OVER_ALLOCATED`).
- `UsageTrendsDto` & `UsageTrendPointDto`: Daily aggregation buckets for trend line and bar charts.

### 3.2 Service Orchestration (`SubscriptionUsageDashboardServiceImpl`)
- Queries active subscriptions without altering lifecycle state.
- Collects quota statuses from `QuotaEvaluationService` with fallback defaults for new accounts.
- Evaluates feature entitlements via `EntitlementEvaluationService` ensuring tenant policies and overrides are honored.
- Aggregates historical meter records from `UsageMeteringService` for daily bucket series.
- Injects payment recovery case data from `PaymentRecoveryService` when past due.

### 3.3 REST API (`CustomerUsageDashboardController`)
Base path: `/api/v1/billing/usage-dashboard`
- `GET /summary`: Unified summary with query parameters `?companyId=&billingAccountId=`.
- `GET /trends`: Historical daily series with `?range=7d|30d|90d`.
- `GET /features`: Granular feature matrix with status explanations.

---

## 4. Frontend Design System & Accessibility

Located at `/app/user/usage/`:
- **`index.html`**: Clean semantic DOM with full ARIA landmarks (`role="region"`, `role="table"`, `aria-label`).
- **`usage.css`**: Enterprise dark mode styling matching HirrApp's modern design system, with responsive CSS grid layout, gradient bars, and high-contrast color tokens.
- **`usage.js`**: Lightweight reactive state machine without framework dependencies.
- **`usage.api.js`**: Secure fetch client using authenticated bearer tokens and proper error handling.
