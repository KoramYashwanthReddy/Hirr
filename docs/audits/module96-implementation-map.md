# Module 96 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-analytics-operational-reporting-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/support-analytics-operational-reporting-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "96",
  "phase": "Phase 20 — Analytics & Business Intelligence",
  "system": "HirrApp Enterprise Support System",
  "title": "Support Analytics Service & Operational Reporting",
  "lastUpdated": "2026-11-15T09:30:00Z",
  "summary": {
    "moduleCode": "MOD-96",
    "primaryDomain": "SUPPORT_OPERATIONAL_ANALYTICS",
    "totalMetrics": 14,
    "totalAgingBuckets": 4,
    "supportedIntervals": [
      "HOURLY",
      "DAILY",
      "WEEKLY",
      "MONTHLY"
    ],
    "supportedPresets": [
      "TODAY",
      "YESTERDAY",
      "LAST_7_DAYS",
      "LAST_30_DAYS",
      "THIS_MONTH",
      "LAST_MONTH",
      "CUSTOM"
    ],
    "supportedBreakdownDimensions": [
      "STATUS",
      "PRIORITY",
      "CATEGORY",
      "CHANNEL"
    ]
  },
  "invariants": [
    "No Fabricated Metrics: Operational analytics are derived strictly from authoritative support tickets and audited transition records",
    "State vs Event Temporal Distinction: Backlog reflects point-in-time open state, whereas volume and throughput reflect bounded historical event counts",
    "Missing Timestamp Integrity: Tickets lacking valid timestamps are excluded from duration metrics and surfaced explicitly in audit metadata",
    "Tenant Isolation: Non-admin users cannot query or export cross-tenant metrics outside their assigned company scope",
    "Auditor Read-Only Enforcement: Support Auditors have comprehensive reporting visibility but zero mutation permissions",
    "Formula Injection Defense: Exported CSV fields are strictly sanitized against spreadsheet execution vulnerabilities"
  ],
  "metrics": [
    {
      "metricKey": "TOTAL_CREATED_TICKETS",
      "displayName": "Total Inbound Tickets",
      "category": "VOLUME",
      "description": "Total count of support tickets created within the specified temporal window",
      "formula": "COUNT(ticket) WHERE createdAt >= start AND createdAt <= end",
      "sourceTable": "support_tickets",
      "unit": "TICKETS"
    },
    {
      "metricKey": "TOTAL_RESOLVED_TICKETS",
      "displayName": "Total Resolved Tickets",
      "category": "THROUGHPUT",
      "description": "Total count of support tickets marked resolved or closed within the specified temporal window",
      "formula": "COUNT(ticket) WHERE resolvedAt >= start AND resolvedAt <= end",
      "sourceTable": "support_tickets",
      "unit": "TICKETS"
    },
    {
      "metricKey": "CURRENT_BACKLOG",
      "displayName": "Current Active Backlog",
      "category": "BACKLOG",
      "description": "Point-in-time count of tickets currently open, pending, or in progress",
      "formula": "COUNT(ticket) WHERE status NOT IN ('RESOLVED', 'CLOSED')",
      "sourceTable": "support_tickets",
      "unit": "TICKETS"
    },
    {
      "metricKey": "AVG_RESOLUTION_DURATION_MINUTES",
      "displayName": "Average Resolution Duration",
      "category": "RESOLUTION",
      "description": "Arithmetic mean of resolution duration for tickets resolved within the window",
      "formula": "AVG(resolvedAt - createdAt) WHERE resolvedAt IS NOT NULL AND status IN ('RESOLVED', 'CLOSED')",
      "sourceTable": "support_tickets",
      "unit": "MINUTES"
    },
    {
      "metricKey": "MEDIAN_RESOLUTION_DURATION_MINUTES",
      "displayName": "Median Resolution Duration",
      "category": "RESOLUTION",
      "description": "50th percentile resolution duration avoiding outlier skew",
      "formula": "PERCENTILE_CONT(0.5) WITHIN GROUP (ORDER BY (resolvedAt - createdAt))",
      "sourceTable": "support_tickets",
      "unit": "MINUTES"
    },
    {
      "metricKey": "NET_BACKLOG_CHANGE",
      "displayName": "Net Backlog Change",
      "category": "BACKLOG",
      "description": "Net difference between created and resolved tickets within the temporal window",
      "formula": "TOTAL_CREATED - TOTAL_RESOLVED",
      "sourceTable": "support_tickets",
      "unit": "TICKETS"
    },
    {
      "metricKey": "REOPEN_RATE_PERCENT",
      "displayName": "Ticket Reopen Rate",
      "category": "QUALITY",
      "description": "Percentage of resolved tickets that experienced at least one reopening transition",
      "formula": "(COUNT(reopenedTickets) / COUNT(resolvedTickets)) * 100",
      "sourceTable": "support_tickets",
      "unit": "PERCENT"
    }
  ],
  "agingBuckets": [
    {
      "bucketCode": "LESS_THAN_24H",
      "displayName": "< 24 Hours",
      "minMinutes": 0,
      "maxMinutes": 1440,
      "urgencyLevel": "LOW"
    },
    {
      "bucketCode": "ONE_TO_TWO_DAYS",
      "displayName": "24 - 48 Hours",
      "minMinutes": 1441,
      "maxMinutes": 2880,
      "urgencyLevel": "MEDIUM"
    },
    {
      "bucketCode": "THREE_TO_SEVEN_DAYS",
      "displayName": "3 - 7 Days",
      "minMinutes": 2881,
      "maxMinutes": 10080,
      "urgencyLevel": "HIGH"
    },
    {
      "bucketCode": "MORE_THAN_SEVEN_DAYS",
      "displayName": "> 7 Days",
      "minMinutes": 10081,
      "maxMinutes": null,
      "urgencyLevel": "CRITICAL"
    }
  ],
  "exportGovernance": {
    "maxExportRows": 10000,
    "sanitizedPrefixes": [
      "=",
      "+",
      "-",
      "@",
      "\t",
      "\r"
    ],
    "supportedFormats": [
      "CSV",
      "JSON"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_10__support_analytics_service_and_operational_reporting.sql` (tables: support_analytics_audit_events, support_analytics_saved_filters)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/analytics/controller/SupportAnalyticsController.java`
  - Endpoints: /api/v1/support/analytics/api/v1/support/analytics, /api/v1/support/analytics/overview, /api/v1/support/analytics/ticket-trends, /api/v1/support/analytics/backlog, /api/v1/support/analytics/resolution, /api/v1/support/analytics/distributions, /api/v1/support/analytics/reports/tickets, /api/v1/support/analytics/metric-definitions, /api/v1/support/analytics/metadata, /api/v1/support/analytics/export/csv
  - Methods: getOperationalOverview, getTicketTrends, getBacklogAnalytics, getResolutionAnalytics, getDistributions, getDetailedTicketReport, getMetricDefinitions, getReportingMetadata, exportOperationalReportCsv
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/AnalyticsFilterRequest.java`
  - Methods: resolveZoneId, resolveTimeRange
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/AnalyticsMetadataDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/BacklogAnalyticsDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/DistributionBreakdownDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/MetricDefinitionDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/OperationalOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/ResolutionAnalyticsDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/TicketReportItemDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/TicketReportPageResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/dto/TicketVolumeTrendDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/entity/SupportAnalyticsAuditEventEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/modules/support/analytics/entity/SupportAnalyticsSavedFilterEntity.java`
  - Methods: prePersist, preUpdate
- `src/main/java/com/hyrrapp/modules/support/analytics/repository/SupportAnalyticsAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/repository/SupportAnalyticsSavedFilterRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/service/SupportAnalyticsService.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/service/impl/SupportAnalyticsServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "classpath:architecture/support-analytics-operational-reporting-catalog.json"; TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED")
  - Methods: init, getOperationalOverview, getTicketVolumeTrends, getBacklogAnalytics, getResolutionAnalytics, getDistributions, getDetailedTicketReport, getMetricDefinitions, getReportingMetadata, exportOperationalReportCsv
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
