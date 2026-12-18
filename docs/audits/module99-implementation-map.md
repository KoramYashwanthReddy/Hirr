# Module 99 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/demand-forecasting-capacity-recurring-problem-catalog.json`
```json
{
  "$schema": "https://json-schema.hyrrapp.com/v1/demand-forecasting-capacity-recurring-problem-catalog.json",
  "catalogVersion": "1.0.0",
  "module": "99",
  "phase": "Phase 20 — Analytics & Business Intelligence",
  "system": "HirrApp Enterprise Support System",
  "title": "Support Demand Forecasting, Capacity Planning & Recurring Problem Analytics",
  "lastUpdated": "2026-11-15T10:48:00Z",
  "summary": {
    "moduleCode": "MOD-99",
    "primaryDomain": "DEMAND_FORECASTING_CAPACITY_RECURRING_PROBLEMS",
    "totalDomains": 3,
    "domains": [
      "DEMAND_FORECASTING",
      "CAPACITY_PLANNING",
      "RECURRING_PROBLEMS"
    ],
    "supportedHorizonsDays": [
      7,
      14,
      30
    ],
    "supportedIntervals": [
      "DAILY",
      "WEEKLY"
    ],
    "supportedDimensions": [
      "OVERALL",
      "CATEGORY",
      "PRIORITY",
      "QUEUE",
      "COMPANY"
    ],
    "forecastingMethods": [
      "MOVING_AVERAGE",
      "WEIGHTED_MOVING_AVERAGE",
      "SEASONAL_NAIVE",
      "FALLBACK_BASELINE"
    ]
  },
  "invariants": [
    "Authoritative Demand Only: Forecasts use authoritative ticket creation timestamps; updates and reopenings are never counted as new demand",
    "No Fabricated Historical Data: When historical data is insufficient for a reliable forecast, honest baseline estimates and explicit limitations are returned",
    "Chronological Backtesting: Evaluation splits historical data chronologically with strict prohibition of future-data leakage",
    "Throughput Proxy Disclosure: Capacity analysis clearly labels historical throughput as an operational proxy rather than actual staffing commitment",
    "Hypothetical Scenarios Non-Mutation: What-if capacity scenarios are strictly simulated calculations that never modify real schedules, assignments, or agent records",
    "Non-Punitive Workload Imbalance: Imbalance metrics focus on queue, team, and department pressure ratios without individual employee rankings",
    "Candidate vs Confirmed Separation: Algorithmic issue clusters are explicitly labeled as candidates and distinguished from confirmed problem records",
    "Tenant Isolation Enforcement: All forecast queries, capacity calculations, and issue groups strictly enforce company boundaries",
    "Auditor Zero-Mutation Guard: Support Auditors possess complete analytics visibility with zero permissions to confirm or reject candidate issue groups"
  ],
  "metrics": [
    {
      "metricKey": "FORECAST_INTAKE_VOLUME",
      "displayName": "Forecast Ticket Intake Volume",
      "category": "DEMAND_FORECASTING",
      "description": "Projected count of incoming support tickets over the selected horizon",
      "formula": "Sum of daily predicted demand points across horizon [t+1, t+H]",
      "unit": "TICKETS"
    },
    {
      "metricKey": "FORECAST_MAE",
      "displayName": "Mean Absolute Error",
      "category": "DEMAND_FORECASTING",
      "description": "Mean absolute difference between backtested forecasts and held-out historical observations",
      "formula": "(1/N) * Sum(|actual_t - forecast_t|)",
      "unit": "TICKETS"
    },
    {
      "metricKey": "FORECAST_WAPE",
      "displayName": "Weighted Absolute Percentage Error",
      "category": "DEMAND_FORECASTING",
      "description": "Total absolute forecast error relative to total actual demand, safe against zero-division",
      "formula": "(Sum(|actual_t - forecast_t|) / Sum(actual_t)) * 100",
      "unit": "PERCENT"
    },
    {
      "metricKey": "PROJECTED_CAPACITY_GAP",
      "displayName": "Projected Capacity Gap / Surplus",
      "category": "CAPACITY_PLANNING",
      "description": "Difference between projected resolution capacity (throughput proxy * days) and forecast demand",
      "formula": "(historicalDailyThroughput * horizonDays) - forecastIntakeVolume",
      "unit": "TICKETS"
    },
    {
      "metricKey": "WORKLOAD_PRESSURE_RATIO",
      "displayName": "Workload Pressure Ratio",
      "category": "CAPACITY_PLANNING",
      "description": "Ratio of total expected workload (backlog + forecast intake) to historical resolution capacity",
      "formula": "(currentBacklog + forecastIntake) / (historicalDailyThroughput * horizonDays)",
      "unit": "RATIO"
    },
    {
      "metricKey": "ISSUE_RECURRENCE_VOLUME",
      "displayName": "Recurring Issue Frequency Volume",
      "category": "RECURRING_PROBLEMS",
      "description": "Total tickets mapped to a verified problem record or candidate recurring cluster",
      "formula": "Count of unique tickets associated with the issue signature",
      "unit": "TICKETS"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_13__support_demand_forecasting_capacity_planning_recurring_problems.sql` (tables: support_forecasting_capacity_audit_events, support_candidate_problem_reviews)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/controller/SupportDemandForecastingController.java`
  - Endpoints: /api/v1/support/analytics/api/v1/support/analytics, /api/v1/support/analytics/forecast/demand, /api/v1/support/analytics/forecast/evaluation, /api/v1/support/analytics/capacity/overview, /api/v1/support/analytics/capacity/scenarios, /api/v1/support/analytics/capacity/imbalance, /api/v1/support/analytics/recurring-issues, /api/v1/support/analytics/recurring-issues/candidates, /api/v1/support/analytics/recurring-issues/candidates/review, /api/v1/support/analytics/forecast/metric-definitions
  - Methods: getDemandForecast, evaluateForecast, getCapacityOverview, simulateCapacityScenario, getWorkloadImbalance, getRecurringIssues, getCandidateIssueGroups, reviewCandidateGroup, getMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/CandidateGroupReviewRequest.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/CandidateGroupReviewResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/CapacityOverviewResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/CapacityScenarioRequest.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/CapacityScenarioResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/DemandForecastRequest.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/DemandForecastResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/ForecastEvaluationResponse.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/ForecastingMetricDefinitionDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/RecurringProblemAnalyticsDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/dto/WorkloadImbalanceDto.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/entity/SupportCandidateProblemReviewEntity.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/entity/SupportForecastingAuditLogEntity.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/repository/SupportCandidateProblemReviewRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/repository/SupportForecastingAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/service/SupportDemandForecastingService.java`
- `src/main/java/com/hyrrapp/modules/support/analytics/forecasting/service/impl/SupportDemandForecastingServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "classpath:architecture/demand-forecasting-capacity-recurring-problem-catalog.json"; TERMINAL_STATUSES = Set.of("RESOLVED", "CLOSED"); DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("UTC"))
  - Methods: init, generateDemandForecast, evaluateForecast, getCapacityOverview, simulateCapacityScenario, getWorkloadImbalance, getRecurringProblemAnalytics, reviewCandidateGroup, getMetricDefinitions
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
