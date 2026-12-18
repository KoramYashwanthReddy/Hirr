# Module 98 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/sla-resolution-experience-intelligence-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/sla-resolution-experience-intelligence-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "98",
  "phase": "Phase 20 — Analytics & Business Intelligence",
  "system": "HirrApp Enterprise Support System",
  "title": "SLA, Resolution, Escalation & Customer Experience Intelligence",
  "lastUpdated": "2026-11-15T10:25:00Z",
  "summary": {
    "moduleCode": "MOD-98",
    "primaryDomain": "SUPPORT_INTELLIGENCE_ANALYTICS",
    "totalDomains": 5,
    "domains": [
      "SLA",
      "RESOLUTION",
      "ESCALATION",
      "CUSTOMER_EXPERIENCE",
      "CROSS_DOMAIN"
    ],
    "supportedPresets": [
      "TODAY",
      "YESTERDAY",
      "LAST_7_DAYS",
      "LAST_30_DAYS",
      "THIS_MONTH",
      "LAST_MONTH",
      "ALL_TIME"
    ]
  },
  "invariants": [
    "Authoritative SLA Integration: SLA compliance and breach calculations rely strictly on verified SLA timers and breach records without guessing",
    "Explicit Denominators: Compliance and escalation rates explicitly document numerators, denominators, and excluded unknown-outcome tickets",
    "Event vs Ticket Distinction: Escalation events and reopening transitions are strictly differentiated from unique ticket counts",
    "Descriptive Non-Causal Analysis: Cross-domain insights present correlations without asserting unsupported causation",
    "No Fabricated Feedback: Customer satisfaction and effort ratings are derived only from authentic survey responses; missing feedback is never treated as negative",
    "Tenant Isolation: Non-admin callers can only view intelligence analytics within their authorized company scope",
    "Auditor Read-Only Enforcement: Support Auditors have comprehensive analytics visibility with zero mutation privileges"
  ],
  "metrics": [
    {
      "metricKey": "SLA_COMPLIANCE_RATE",
      "displayName": "SLA Compliance Rate",
      "category": "SLA",
      "description": "Percentage of eligible tickets that met their resolution SLA target",
      "formula": "(compliantCount / (compliantCount + breachedCount)) * 100",
      "unit": "PERCENT"
    },
    {
      "metricKey": "FIRST_RESPONSE_COMPLIANCE_RATE",
      "displayName": "First Response SLA Compliance",
      "category": "SLA",
      "description": "Percentage of eligible tickets meeting first-response SLA targets",
      "formula": "(firstResponseMetCount / eligibleFirstResponseCount) * 100",
      "unit": "PERCENT"
    },
    {
      "metricKey": "REOPENING_RATE_PERCENT",
      "displayName": "Ticket Reopening Rate",
      "category": "RESOLUTION",
      "description": "Percentage of resolved tickets that experienced reopening",
      "formula": "(uniqueReopenedTickets / totalResolvedTickets) * 100",
      "unit": "PERCENT"
    },
    {
      "metricKey": "ESCALATION_RATE_PERCENT",
      "displayName": "Ticket Escalation Rate",
      "category": "ESCALATION",
      "description": "Percentage of eligible tickets with at least one escalation event",
      "formula": "(uniqueEscalatedTickets / totalEligibleTickets) * 100",
      "unit": "PERCENT"
    },
    {
      "metricKey": "CSAT_POSITIVE_RATE",
      "displayName": "CSAT Positive Feedback Rate",
      "category": "CUSTOMER_EXPERIENCE",
      "description": "Percentage of survey respondents rating 4 or 5 out of 5",
      "formula": "(positiveResponses / totalResponses) * 100",
      "unit": "PERCENT"
    },
    {
      "metricKey": "REPEAT_CONTACT_RATE",
      "displayName": "Repeat Contact Rate",
      "category": "CUSTOMER_EXPERIENCE",
      "description": "Percentage of customers creating more than one ticket within 14 days",
      "formula": "(repeatContactCustomers / totalContactingCustomers) * 100",
      "unit": "PERCENT"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_12__sla_resolution_escalation_customer_experience_intelligence.sql` (tables: support_intelligence_analytics_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/controller/SupportIntelligenceAnalyticsController.java`
  - Endpoints: /api/v1/support/analytics/api/v1/support/analytics, /api/v1/support/analytics/sla/overview, /api/v1/support/analytics/sla/trends, /api/v1/support/analytics/sla/breakdown, /api/v1/support/analytics/resolution/intelligence, /api/v1/support/analytics/escalations, /api/v1/support/analytics/customer-experience/overview, /api/v1/support/analytics/customer-experience/trends, /api/v1/support/analytics/experience-resolution, /api/v1/support/analytics/intelligence/metric-definitions
  - Methods: getSlaOverview, getSlaTrends, getSlaBreakdown, getResolutionIntelligence, getEscalationIntelligence, getCustomerExperienceOverview, getCustomerExperienceTrends, getCrossDomainAnalysis, getMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/CrossDomainIntelligenceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/CustomerExperienceOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/CustomerExperienceTrendsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/EscalationIntelligenceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/IntelligenceMetricDefinitionDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/ResolutionIntelligenceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/SlaBreakdownResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/SlaIntelligenceOverviewDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/dto/SlaTrendsResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/entity/SupportIntelligenceAuditLogEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/repository/SupportIntelligenceAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/service/SupportIntelligenceAnalyticsService.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/intelligence/service/impl/SupportIntelligenceAnalyticsServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "classpath:architecture/sla-resolution-experience-intelligence-catalog.json"; TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED")
  - Methods: init, getSlaOverview, getSlaTrends, getSlaBreakdown, getResolutionIntelligence, getEscalationIntelligence, getCustomerExperienceOverview, getCustomerExperienceTrends, getCrossDomainAnalysis, getMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
