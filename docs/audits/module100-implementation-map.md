# Module 100 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/executive-dashboards-reports-exports-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/executive-dashboards-reports-exports-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "100",
  "phase": "Phase 20 — Analytics & Business Intelligence",
  "system": "HirrApp Enterprise Support System",
  "title": "Executive Dashboards, Company-Level Reports & Auditable Data Exports",
  "lastUpdated": "2026-11-15T11:08:00Z",
  "summary": {
    "moduleCode": "MOD-100",
    "primaryDomain": "EXECUTIVE_ANALYTICS_REPORTS_EXPORTS",
    "totalDomains": 3,
    "domains": [
      "EXECUTIVE_DASHBOARDS",
      "COMPANY_REPORTS",
      "AUDITABLE_DATA_EXPORTS"
    ],
    "supportedReportTypes": [
      "EXECUTIVE_SUMMARY",
      "OPERATIONAL_PERFORMANCE",
      "SLA_AND_ESCALATION",
      "CUSTOMER_EXPERIENCE",
      "CAPACITY_AND_RECURRING"
    ],
    "supportedExportFormats": [
      "CSV",
      "JSON"
    ],
    "exportRetentionDays": 7
  },
  "invariants": [
    "No Competing Analytics Engine: Executive metrics aggregate verified upstream services (Modules 96-99) without duplicating business logic",
    "Formula Injection Defense: All CSV cell values beginning with '=', '+', '-', '@', tab, or CR are strictly sanitized per OWASP CWE-1236",
    "Export Lifecycle Governance: Export requests follow strict state transitions (QUEUED -> PROCESSING -> COMPLETED / FAILED -> EXPIRED)",
    "Secure File Storage: Export files are persisted outside public web roots with cryptographically secure references and SHA-256 integrity checksums",
    "Re-Authorization on Download: Possession of an export ID is insufficient; downloads re-verify requester identity and active tenant scope",
    "Tenant Isolation Enforcement: All executive queries, reports, and exported datasets strictly enforce tenant boundaries",
    "Auditor Zero-Mutation Guard: Support Auditors enjoy complete reporting and audit inspection visibility with zero privileges to trigger export mutations",
    "Zero Fabricated Metrics: Missing or indeterminate metrics are explicitly displayed as unavailable rather than manufactured"
  ],
  "metrics": [
    {
      "metricKey": "EXECUTIVE_HEALTH_SCORE",
      "displayName": "Executive Support Health Index",
      "category": "EXECUTIVE_DASHBOARD",
      "description": "Multi-factor composite representation of SLA adherence, resolution rate, and customer satisfaction",
      "formula": "Weighted combination of SLA compliance rate, CSAT positive rate, and resolution rate",
      "unit": "INDEX_100"
    },
    {
      "metricKey": "TOTAL_CASE_VOLUME",
      "displayName": "Total Support Case Volume",
      "category": "EXECUTIVE_DASHBOARD",
      "description": "Total cases created during the selected period across authorized scope",
      "formula": "Count of canonical support tickets created in window",
      "unit": "CASES"
    },
    {
      "metricKey": "NET_BACKLOG_EVOLUTION",
      "displayName": "Net Backlog Evolution Rate",
      "category": "COMPANY_REPORTS",
      "description": "Rate of backlog growth or reduction over the measurement period",
      "formula": "Current Backlog - Initial Backlog",
      "unit": "CASES"
    },
    {
      "metricKey": "EXPORT_RECORD_COUNT",
      "displayName": "Exported Record Count",
      "category": "AUDITABLE_DATA_EXPORTS",
      "description": "Total records extracted and written to the authorized export artifact",
      "formula": "Count of exported data rows",
      "unit": "ROWS"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_14__executive_dashboards_company_reports_auditable_exports.sql` (tables: support_executive_export_requests, support_executive_export_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/controller/SupportExecutiveDashboardExportController.java`
  - Endpoints: /api/v1/support/analytics/executive/api/v1/support/analytics/executive, /api/v1/support/analytics/executive/overview, /api/v1/support/analytics/executive/company-health, /api/v1/support/analytics/executive/reports, /api/v1/support/analytics/executive/exports, /api/v1/support/analytics/executive/exports/{exportId}, /api/v1/support/analytics/executive/exports/{exportId}/download, /api/v1/support/analytics/executive/exports/audit, /api/v1/support/analytics/executive/metric-definitions
  - Methods: getExecutiveOverview, getCompanyHealthCards, getCompanyReport, createExportRequest, listExportRequests, getExportStatus, downloadExport, listExportAuditLogs, getMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/CompanySupportHealthDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/CompanySupportReportRequest.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/CompanySupportReportResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/CreateExportRequest.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/ExecutiveDashboardOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/ExecutiveMetricDefinitionDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/ExportAuditLogDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/ExportDownloadDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/dto/ExportRequestSummaryDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/entity/SupportExecutiveExportAuditLogEntity.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/entity/SupportExecutiveExportRequestEntity.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/repository/SupportExecutiveExportAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/repository/SupportExecutiveExportRequestRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/service/SupportExecutiveDashboardExportService.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/service/impl/SupportExecutiveDashboardExportServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "classpath:architecture/executive-dashboards-reports-exports-catalog.json"; TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED"); DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("UTC"))
  - Methods: init, getExecutiveOverview, getCompanyHealthCards, getCompanyReport, createExportRequest, listExportRequests, getExportStatus, downloadExport, listExportAuditLogs, getMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/analytics/executive/util/ExecutiveExportCsvUtil.java`
  - Constants: DANGEROUS_PREFIXES = {'=', '+', '-', '@', '\t', '\r'}
  - Methods: sanitizeCell, formatRow, calculateSha256
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
