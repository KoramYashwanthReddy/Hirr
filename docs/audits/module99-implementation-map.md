# Module 99 — Implementation Map & Governance Specification
## Support Demand Forecasting, Capacity Planning & Recurring Problem Analytics
### Phase 20 — Analytics & Business Intelligence | HirrApp Ultimate Enterprise Support System

---

## 1. Scope & Frozen Roadmap Alignment
- **Module ID**: 99
- **Phase**: Phase 20 (Analytics & Business Intelligence)
- **Roadmap Predecessors**:
  - Module 96: Support Analytics Service & Operational Reporting (`V295_10`)
  - Module 97: Agent, Team, Queue & Department Performance Analytics (`V295_11`)
  - Module 98: SLA, Resolution, Escalation & Customer Experience Intelligence (`V295_12`)
- **Strict Scope**: Implement Module 99 only. Do NOT implement Module 100 (*Executive Dashboards, Company-Level Reports & Auditable Data Exports*).

---

## 2. Authoritative Data Sources & Integration Targets
1. **Demand Time Series**: `SupportTicketService.getAllTickets()` provides canonical support tickets. Only `createdAt` timestamps represent new ticket creation demand; `updatedAt` and `reopened` tickets are strictly excluded from incoming demand time series.
2. **Capacity Planning (Module 54)**: `CapacityPlanningService` provides queue and team baseline capacities; when detailed agent rosters are missing, daily resolved ticket rates are explicitly presented as a **Throughput Proxy**, avoiding fabricated staffing schedules.
3. **Problem Management (Module 64)**: `ProblemManagementService` and `RecurringIssueDetectionService` provide confirmed problem records and candidate detection candidate workflows. Candidate clusters are strictly differentiated from confirmed root causes.

---

## 3. Database Migration Specification (`V295_13`)
- Migration: `src/main/resources/db/manual/V295_13__support_demand_forecasting_capacity_planning_recurring_problems.sql`
- Performance Indexes:
  - `idx_st_forecast_created`: `support_tickets(company_id, created_at DESC)`
  - `idx_st_forecast_cat_prio`: `support_tickets(category_name, priority, created_at DESC)`
- Audit Table:
  - `support_forecasting_capacity_audit_events`: Records forecast executions, scenario simulations, and candidate reviews with user, company, domain, execution duration, and timestamp.
- Candidate Review Table:
  - `support_candidate_problem_reviews`: Stores candidate review actions (`CONFIRM`, `REJECT`) with auditor guards.

---

## 4. API Endpoint Contract
Base path: `/api/v1/support/analytics` (and `/api/support/analytics` alias)

| Method | Endpoint | Security Annotation | Description |
|:---|:---|:---|:---|
| `GET` | `/forecast/demand` | `@PreAuthorize("@supportSecurity.canViewDemandForecast()")` | Generates historical observations & forecast series for 7/14/30d |
| `GET` | `/forecast/evaluation` | `@PreAuthorize("@supportSecurity.canViewDemandForecast()")` | Chronological backtesting with MAE, RMSE, WAPE vs Baseline |
| `GET` | `/capacity/overview` | `@PreAuthorize("@supportSecurity.canViewCapacityAnalytics()")` | Backlog, throughput proxy, projected intake, capacity gap |
| `POST` | `/capacity/scenarios` | `@PreAuthorize("@supportSecurity.canRunCapacityScenarios()")` | Simulated what-if throughput +/- %, additional resolvers |
| `GET` | `/capacity/imbalance` | `@PreAuthorize("@supportSecurity.canViewCapacityAnalytics()")` | Queue/team pressure ratios without individual agent rankings |
| `GET` | `/recurring-issues` | `@PreAuthorize("@supportSecurity.canViewRecurringProblemAnalytics()")` | Authoritative problem links and high-frequency recurring patterns |
| `GET` | `/recurring-issues/candidates` | `@PreAuthorize("@supportSecurity.canViewRecurringProblemAnalytics()")` | Algorithmic candidate issue groupings with similarity scores |
| `POST` | `/recurring-issues/candidates/review` | `@PreAuthorize("@supportSecurity.canReviewCandidateProblems()")` | Confirm or reject candidate group (auditors blocked) |
| `GET` | `/forecast/metric-definitions` | `@PreAuthorize("isAuthenticated()")` | Catalog formulas, horizons, methods, and limitations |

---

## 5. Architectural Invariants
1. **Authoritative Demand Intake**: Updates and reopenings are never counted as new demand.
2. **Honest Baseline Fallback**: Missing periods or small sample sizes (< 7 days) explicitly trigger fallback baselines and declare calibrated intervals unavailable.
3. **Chronological Backtesting**: Training and testing sets are strictly partitioned on chronological cutoffs; future-data leakage is impossible.
4. **Non-Mutating Scenarios**: What-if scenario modeling is an in-memory computational simulation; real shifts and assignments remain untouched.
5. **Separation of Candidates vs Root Causes**: Text/frequency clusters are designated as `CANDIDATE_GROUP` and never misrepresented as confirmed root causes.
6. **Tenant Boundaries**: Cross-tenant forecast requests are rejected with `BadRequestException` or `AccessDeniedException`.
7. **Auditor Guard**: Auditors enjoy full read-only visibility into forecasts and capacity, but are prohibited from reviewing or mutating candidate groups.

