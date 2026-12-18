# Module 97 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/performance-analytics-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/performance-analytics-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "97",
  "phase": "Phase 20 — Analytics & Business Intelligence",
  "system": "HirrApp Enterprise Support System",
  "title": "Agent, Team, Queue & Department Performance Analytics",
  "lastUpdated": "2026-11-15T09:47:00Z",
  "summary": {
    "moduleCode": "MOD-97",
    "primaryDomain": "ORGANIZATIONAL_PERFORMANCE_ANALYTICS",
    "totalDimensions": 4,
    "dimensions": [
      "AGENT",
      "TEAM",
      "QUEUE",
      "DEPARTMENT"
    ],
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
      "ALL_TIME"
    ]
  },
  "invariants": [
    "Authoritative Data Only: Metrics derived strictly from ticket ownership records, ticket lifecycle timestamps, and validated team/queue memberships",
    "No Artificial Composite Scores: Avoid opaque scoring algorithms or punitive rankings; display raw, explainable workload and throughput metrics",
    "Current vs Historical Ownership Distinction: Current assignee reflects state; resolution attribution reflects agent who completed resolution",
    "Queue Waiting vs Total Age Distinction: Total ticket age is not equated with queue wait time",
    "Disclosure of Missing History: Incomplete assignment records surface explicit data-completeness disclosures rather than fabricated events",
    "Tenant Isolation: Non-admin callers can only view performance metrics within their authorized company scope",
    "Auditor Zero-Mutation Guard: Support Auditors have comprehensive read-only reporting access across all organizational dimensions"
  ],
  "metrics": [
    {
      "metricKey": "AGENT_CURRENT_WORKLOAD",
      "displayName": "Current Assigned Tickets",
      "category": "WORKLOAD",
      "dimension": "AGENT",
      "description": "Point-in-time active tickets assigned to the agent",
      "formula": "COUNT(ticket) WHERE assignedAgentId = :id AND status NOT IN ('RESOLVED', 'CLOSED')",
      "unit": "TICKETS"
    },
    {
      "metricKey": "AGENT_PERIOD_RESOLUTIONS",
      "displayName": "Tickets Resolved in Period",
      "category": "THROUGHPUT",
      "dimension": "AGENT",
      "description": "Tickets resolved by or assigned to agent at resolution time within window",
      "formula": "COUNT(ticket) WHERE assignedAgentId = :id AND resolvedAt >= :start AND resolvedAt <= :end",
      "unit": "TICKETS"
    },
    {
      "metricKey": "AGENT_AVG_RESOLUTION_TIME",
      "displayName": "Avg Resolution Duration",
      "category": "EFFICIENCY",
      "dimension": "AGENT",
      "description": "Mean resolution duration for tickets resolved by agent",
      "formula": "AVG(resolvedAt - createdAt) WHERE assignedAgentId = :id AND resolvedAt IS NOT NULL",
      "unit": "MINUTES"
    },
    {
      "metricKey": "TEAM_WORKLOAD_DISTRIBUTION",
      "displayName": "Team Workload Distribution",
      "category": "WORKLOAD",
      "dimension": "TEAM",
      "description": "Active ticket distribution across team members",
      "formula": "GROUP_BY(assignedAgentId) COUNT(ticket) WHERE assignedTeamId = :id",
      "unit": "DISTRIBUTION"
    },
    {
      "metricKey": "QUEUE_INTAKE_VS_COMPLETION",
      "displayName": "Queue Intake vs Completion",
      "category": "THROUGHPUT",
      "dimension": "QUEUE",
      "description": "Net throughput comparison between tickets entering and leaving the queue",
      "formula": "INTAKE_COUNT - COMPLETION_COUNT",
      "unit": "TICKETS"
    },
    {
      "metricKey": "DEPARTMENT_TEAM_CONTRIBUTION",
      "displayName": "Department Team Contribution",
      "category": "ORGANIZATION",
      "dimension": "DEPARTMENT",
      "description": "Volume of department tickets handled by constituent teams",
      "formula": "GROUP_BY(assignedTeamId) COUNT(ticket) WHERE departmentId = :id",
      "unit": "DISTRIBUTION"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_11__agent_team_queue_department_performance_analytics.sql` (tables: support_performance_analytics_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/controller/SupportPerformanceAnalyticsController.java`
  - Endpoints: /api/v1/support/analytics/api/v1/support/analytics, /api/v1/support/analytics/agents/performance, /api/v1/support/analytics/agents/{agentId}, /api/v1/support/analytics/teams/performance, /api/v1/support/analytics/teams/{teamId}, /api/v1/support/analytics/queues/performance, /api/v1/support/analytics/queues/{queueId}, /api/v1/support/analytics/departments/performance, /api/v1/support/analytics/departments/{departmentId}, /api/v1/support/analytics/performance/comparison, /api/v1/support/analytics/performance/metric-definitions
  - Methods: getAgentPerformance, getAgentDetail, getTeamPerformance, getTeamDetail, getQueuePerformance, getQueueDetail, getDepartmentPerformance, getDepartmentDetail, comparePerformance, getPerformanceMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/AgentDetailPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/AgentPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/DepartmentDetailPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/DepartmentPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/PerformanceComparisonRequest.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/PerformanceComparisonResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/PerformanceMetricDefinitionDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/QueueDetailPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/QueuePerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/TeamDetailPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/dto/TeamPerformanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/entity/SupportPerformanceAuditLogEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/repository/SupportPerformanceAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/service/SupportPerformanceAnalyticsService.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/performance/service/impl/SupportPerformanceAnalyticsServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "classpath:architecture/performance-analytics-catalog.json"; TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED")
  - Methods: init, getAgentPerformance, getAgentDetail, getTeamPerformance, getTeamDetail, getQueuePerformance, getQueueDetail, getDepartmentPerformance, getDepartmentDetail, comparePerformance, getPerformanceMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
