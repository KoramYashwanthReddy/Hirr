# Module 96 Implementation Map: Support Analytics Service & Operational Reporting

**Module:** Module 96  
**Phase:** Phase 20 — Analytics & Business Intelligence  
**System:** HirrApp Ultimate Enterprise Support System  
**Implementation Date:** 2026-11-15  

---

## 1. Executive Summary & Objective

Module 96 provides the foundational enterprise operational reporting and analytics engine for the HirrApp Support Platform. It computes core operational metrics—such as inbound volume trends, active backlog by status/priority/category/channel, aging distribution buckets, resolution durations (mean and median), and reopening rates—directly from authoritative support ticket records.

The architecture strictly distinguishes:
- **Point-in-time backlog metrics**: Active unclosed tickets evaluated against current wall-clock time.
- **Historical window metrics**: Bounded event volumes (tickets created, tickets resolved) grouped by date or interval buckets.

---

## 2. Invariants & Guardrails

1. **Strictly Non-Fabricated Data**: All metrics are aggregated directly from authoritative ticket tables and memory caches. No mock metrics, dummy curves, or fabricated SLA breaches.
2. **Missing Timestamp Handling**: Records missing `createdAt` or `resolvedAt` are strictly excluded from duration calculations and reported in `AnalyticsMetadataDto.excludedMissingRecordsCount`.
3. **Multi-Tenant Scoping**: Tenant company isolation is enforced at the service and controller boundary. Non-administrators can only query tickets for their own `companyId`.
4. **Auditor Read-Only Access**: Support Auditors have full access to reporting dashboards and exports, but are strictly prohibited from mutating configurations.
5. **Formula Injection Sanitization**: All CSV export rows escape spreadsheet calculation characters (`=`, `+`, `-`, `@`) to prevent CSV injection vulnerabilities.

---

## 3. Database Architecture & Optimization

- **Migration**: `src/main/resources/db/manual/V295_10__support_analytics_service_and_operational_reporting.sql`
- **Performance Indexes on `support_tickets`**:
  - `idx_st_analytics_comp_created`: `(company_id, created_at)`
  - `idx_st_analytics_comp_status`: `(company_id, status)`
  - `idx_st_analytics_status_created`: `(status, created_at)`
  - `idx_st_analytics_resolved_at`: `(resolved_at)`
- **Reporting Audit / Saved Views**:
  - `support_analytics_audit_events`: logs report generation, query parameters, latency, and export activities.

---

## 4. REST API Contract

Base Path: `/api/v1/support/analytics`

1. `GET /overview` — High-level operational overview KPIs (created, resolved, backlog, avg/median resolution, reopen rate).
2. `GET /ticket-trends` — Time-series volume trends (created count, resolved count, net change) by hourly/daily/weekly/monthly interval.
3. `GET /backlog` — Current active backlog categorized by status, priority, category, channel, and 4 aging buckets (`<24h`, `24-48h`, `3-7d`, `>7d`).
4. `GET /resolution` — In-depth resolution analytics, duration distributions, and outliers.
5. `GET /distributions` — Breakdown proportions for status, priority, category, and intake channel.
6. `GET /reports/tickets` — Paginated and filtered detailed ticket report.
7. `GET /metric-definitions` — Dictionary of all metrics, formulas, data sources, and units.
8. `GET /metadata` — Execution metadata, reporting timezone, period bounds, and data freshness.
9. `GET /export/csv` — Secure formula-sanitized CSV export of the filtered ticket report.

---

## 5. Security & Authorization

- Integration with `SupportSecurityEvaluator`:
  - `canViewGlobalSupportAnalytics()`
  - `canViewCompanySupportAnalytics(Long companyId)`
  - `canExportSupportAnalytics()`
- Strict audit logging for CSV exports.

---

## 6. Frontend Administration

- Workspace: `frontend/app/support-analytics/`
  - `index.html` & `support-analytics.html`
  - `support-analytics.css`
  - `support-analytics.api.js`
  - `support-analytics.js`

