# Module 100 — Implementation Map & Governance Specification
## Executive Dashboards, Company-Level Reports & Auditable Data Exports
### Phase 20 — Analytics & Business Intelligence | HirrApp Ultimate Enterprise Support System

---

## 1. Scope & Frozen Roadmap Alignment
- **Module ID**: 100
- **Phase**: Phase 20 (Analytics & Business Intelligence) — Final Module in Phase 20
- **Roadmap Predecessors Verified**:
  - Module 96: Support Analytics Service & Operational Reporting (`V295_10`)
  - Module 97: Agent, Team, Queue & Department Performance Analytics (`V295_11`)
  - Module 98: SLA, Resolution, Escalation & Customer Experience Intelligence (`V295_12`)
  - Module 99: Support Demand Forecasting, Capacity Planning & Recurring Problem Analytics (`V295_13`)
- **Strict Scope**: Implement Module 100 only. Do NOT implement Module 101 or later.

---

## 2. Upstream Integration Strategy
Module 100 serves as the authoritative executive aggregation and export layer:
1. **Executive Summary & Operational Overview**: Reuses `SupportAnalyticsService` (Module 96) for volume trends, backlog distribution, and operational metrics.
2. **Team & Queue Performance**: Reuses `SupportPerformanceAnalyticsService` (Module 97) for organizational breakdowns and load comparisons.
3. **SLA & Customer Experience**: Reuses `SupportIntelligenceAnalyticsService` (Module 98) for SLA compliance, resolution median/mean, escalations, and CSAT/CES sentiment.
4. **Demand & Capacity Forecasts**: Reuses `SupportDemandForecastingService` (Module 99) for projected demand intake, capacity outlook, and recurring issue clusters.
5. **Auditable Exports**: Streams data directly from authoritative ticket entities into RFC 4180 CSV with OWASP formula injection defenses (`=, +, -, @, \t, \r` neutralized with `'`).

---

## 3. Database Migration Specification (`V295_14`)
- Migration: `src/main/resources/db/manual/V295_14__executive_dashboards_company_reports_auditable_exports.sql`
- Tables:
  1. `support_executive_export_requests`:
     - Tracks export lifecycle (`QUEUED`, `PROCESSING`, `COMPLETED`, `FAILED`, `EXPIRED`, `CANCELLED`).
     - Stores `export_id`, `report_type`, `requested_by_id`, `company_scope`, `format`, `record_count`, `file_size_bytes`, `storage_path`, `sha256_hash`, `expires_at`, `created_at`, `completed_at`.
     - Indexes on `export_id`, `requested_by_id`, `company_scope`, `status`, `created_at`.
  2. `support_executive_export_audit_events`:
     - Tracks report and export interactions (`REPORT_VIEWED`, `EXPORT_REQUESTED`, `EXPORT_DOWNLOADED`, `EXPORT_EXPIRED`).
     - Indexes on `event_id`, `export_id`, `user_id`, `company_scope`, `created_at`.

---

## 4. API Endpoint Contract
Base path: `/api/v1/support/analytics` (and `/api/support/analytics`)

| Method | Endpoint | Security Annotation | Description |
|:---|:---|:---|:---|
| `GET` | `/executive/overview` | `@PreAuthorize("@supportSecurity.canViewExecutiveDashboard()")` | Executive-level health index, KPIs, volume, SLA & CSAT trends |
| `GET` | `/executive/company-health` | `@PreAuthorize("@supportSecurity.canViewExecutiveDashboard()")` | Cross-company health cards for authorized global admins |
| `GET` | `/executive/reports` | `@PreAuthorize("@supportSecurity.canViewCompanySupportReports()")` | Paginated, filtered company support reports |
| `POST` | `/executive/exports` | `@PreAuthorize("@supportSecurity.canCreateSupportExports()")` | Creates and queues an auditable export request (CSV/JSON) |
| `GET` | `/executive/exports` | `@PreAuthorize("@supportSecurity.canViewCompanySupportReports()")` | Lists export requests for the current user/company |
| `GET` | `/executive/exports/{exportId}` | `@PreAuthorize("@supportSecurity.canViewCompanySupportReports()")` | Retrieves export status, record count, and download readiness |
| `GET` | `/executive/exports/{exportId}/download` | `@PreAuthorize("@supportSecurity.canDownloadSupportExports()")` | Secure download endpoint with scope re-verification & SHA-256 |
| `GET` | `/executive/exports/audit` | `@PreAuthorize("@supportSecurity.canViewExportAuditLogs()")` | Auditable log of report views and export downloads |
| `GET` | `/executive/metric-definitions` | `@PreAuthorize("isAuthenticated()")` | Catalog formulas, definitions, and limitations |

---

## 5. Architectural Invariants
1. **No Competing Analytics Engine**: Reuses verified services from Modules 96-99 without duplicating calculation code.
2. **Strict Formula Injection Defense**: All user-controlled text cells starting with `=`, `+`, `-`, `@`, `\t`, `\r` are sanitized by prefixing `'`.
3. **Download Re-Authorization**: Possession of an export ID does not grant access; tenant scope and user permissions are checked at download time.
4. **Export Expiration Enforcement**: Exports expire after 7 days; expired files return HTTP 410 Gone / 400 Bad Request.
5. **Auditor Zero-Mutation Guard**: Auditors have read-only visibility into reports and audit logs, but cannot create exports.

