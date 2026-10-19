# Module 07 — Billing Interval Domain Design

## 1. Overview
Module 07 introduces a robust, flexible billing interval domain model for HirrApp. Rather than restricting plans to rigid hardcoded strings, intervals are modeled through standard units of measurement and explicit cycle counts.

---

## 2. Interval Units (`BillingIntervalUnit`)
The domain models billing frequency via `BillingIntervalUnit`:
- `DAY`: Daily billing cycles.
- `WEEK`: Weekly or multi-week cycles (e.g. bi-weekly).
- `MONTH`: Monthly, quarterly (3 months), semi-annual (6 months), or custom month intervals.
- `YEAR`: Annual (1 year), biennial (2 years), or multi-year enterprise intervals.

---

## 3. Approved Commercial Configurations
The value object `BillingScheduleConfiguration` encapsulates approved intervals:

| Configuration | Unit | Count | Legacy Mapping | Commercial Usage |
|---|---|---|---|---|
| Daily | `DAY` | 1 | `DAILY` | Short-term access, specialized testing |
| Weekly | `WEEK` | 1 | `WEEKLY` | Contractor / sprint-based candidate access |
| Bi-Weekly | `WEEK` | 2 | `BIWEEKLY` | Pay-period aligned recruiter plans |
| Monthly | `MONTH` | 1 | `MONTHLY` | Standard core recurring subscription |
| Quarterly | `MONTH` | 3 | `QUARTERLY` | 3-month recruiter commitment |
| Semi-Annual | `MONTH` | 6 | `SEMI_ANNUAL` | 6-month corporate hiring campaign |
| Annual | `YEAR` | 1 | `ANNUAL` | Primary annual enterprise plan |
| Biennial | `YEAR` | 2 | `BIENNIAL` | Multi-year enterprise negotiated plan |

---

## 4. Domain Validation & Limits
`BillingScheduleConfiguration` enforces strict invariants:
- **Non-null Unit:** Unit must not be null for any recurring subscription.
- **Positive Count:** Interval count must be strictly greater than zero (`count > 0`).
- **Defensive Upper Bounds:**
  - `DAY`: Maximum 365 days.
  - `WEEK`: Maximum 52 weeks.
  - `MONTH`: Maximum 24 months.
  - `YEAR`: Maximum 5 years.
Configurations violating these limits are rejected immediately with `InvalidBillingIntervalException`.
