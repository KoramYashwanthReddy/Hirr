# Module 107 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/service-health-monitoring-metrics-alerting-catalog.json`
```json
{
  "module": "MODULE_107_SERVICE_HEALTH_MONITORING_METRICS_ALERTING_OPERATIONAL_DASHBOARDS",
  "phase": "PHASE_22_RELIABILITY_OBSERVABILITY_PERFORMANCE",
  "title": "Service Health Monitoring, Metrics, Alerting & Operational Dashboards",
  "version": "1.0.0",
  "domains": [
    {
      "id": "SERVICE_HEALTH_REGISTRY",
      "name": "Service Health Registry & State Machine",
      "description": "Authoritative registry of monitored microservices and modular monolith components, tracking liveness, readiness, health state, and dependency degradation.",
      "healthStates": [
        "HEALTHY",
        "DEGRADED",
        "UNHEALTHY",
        "UNKNOWN",
        "MAINTENANCE"
      ],
      "readinessStates": [
        "READY",
        "NOT_READY",
        "DEGRADED"
      ],
      "livenessStates": [
        "ALIVE",
        "DEADLOCKED",
        "FATAL_FAILURE"
      ]
    },
    {
      "id": "HEALTH_CHECK_FRAMEWORK",
      "name": "Bounded Health Check Probing Framework",
      "description": "Probes system components with strict timeouts (<= 2000ms), separating liveness from readiness and isolating critical dependencies from optional ones.",
      "probeTargets": [
        "POSTGRESQL",
        "REDIS_CACHE",
        "ASYNC_WORKERS",
        "OUTBOX_EVENT_QUEUE",
        "INTERNAL_SERVICES"
      ],
      "criticalityLevels": [
        "CRITICAL",
        "NON_CRITICAL",
        "DIAGNOSTIC"
      ]
    },
    {
      "id": "METRICS_COLLECTION",
      "name": "Telemetry Normalization & Low-Cardinality Metrics",
      "description": "Collects and normalizes application runtime metrics from Micrometer without high-cardinality label pollution.",
      "collectedMetrics": [
        "http_requests_total",
        "http_errors_total",
        "http_p95_latency_ms",
        "jvm_heap_used_percent",
        "jvm_thread_count",
        "db_pool_utilization_percent",
        "redis_fallback_active",
        "outbox_events_lag"
      ]
    },
    {
      "id": "ALERT_RULE_MANAGEMENT",
      "name": "Configurable Alert Rule Management",
      "description": "Rule definitions mapping metric breaches to operational severity levels with evaluation windows and consecutive failure thresholds.",
      "operators": [
        ">",
        "<",
        ">=",
        "<=",
        "=="
      ],
      "severities": [
        "SEV_1_CRITICAL",
        "SEV_2_MAJOR",
        "SEV_3_MODERATE",
        "SEV_4_INFORMATIONAL"
      ]
    },
    {
      "id": "ALERT_LIFECYCLE_ENGINE",
      "name": "Alert Lifecycle & Deduplication Engine",
      "description": "Stable fingerprint deduplication, incident occurrence tracking, operator acknowledgement with investigation notes, resolution verification, and audit logging.",
      "lifecycleStates": [
        "FIRING",
        "ACKNOWLEDGED",
        "RESOLVED",
        "SUPPRESSED"
      ],
      "fingerprintStrategy": "sha256(ruleName:serviceId:metricName:environment)"
    },
    {
      "id": "ALERT_NOTIFICATION_DISPATCH",
      "name": "Idempotent Alert Notification Delivery",
      "description": "Integrates firing and recovery events into HirrApp NotificationService using deterministic idempotency keys preventing alert spam.",
      "channels": [
        "IN_APP_NOTIFICATION",
        "AUDIT_LOG",
        "OPERATIONAL_DASHBOARD"
      ]
    },
    {
      "id": "OPERATIONAL_DASHBOARDS",
      "name": "SRE Operational Dashboard & Investigation Workspace",
      "description": "Comprehensive operations console featuring aggregated health cards, filterable service tables, active alert lists, acknowledgement actions, and rule configuration.",
      "endpoints": [
        "GET /api/v1/support/health-monitoring/catalog",
        "GET /api/v1/support/health-monitoring/dashboard/summary",
        "GET /api/v1/support/health-monitoring/services",
        "GET /api/v1/support/health-monitoring/services/{serviceId}",
        "POST /api/v1/support/health-monitoring/services/probe",
        "POST /api/v1/support/health-monitoring/services",
        "GET /api/v1/support/health-monitoring/alerts",
        "GET /api/v1/support/health-monitoring/alerts/{alertId}",
        "POST /api/v1/support/health-monitoring/alerts/{alertId}/acknowledge",
        "POST /api/v1/support/health-monitoring/alerts/{alertId}/resolve",
        "POST /api/v1/support/health-monitoring/alerts/{alertId}/suppress",
        "GET /api/v1/support/health-monitoring/rules",
        "POST /api/v1/support/health-monitoring/rules",
        "PUT /api/v1/support/health-monitoring/rules/{ruleId}"
      ]
    }
  ],
  "invariants": [
    {
      "id": "INV-MON-01",
      "name": "Decoupled Liveness & Readiness Guarantee",
      "description": "Process liveness is decoupled from downstream dependency status. PostgreSQL or Redis downtime affects Readiness and overall Health without failing liveness probes or causing fatal cascading pod restarts."
    },
    {
      "id": "INV-MON-02",
      "name": "Bounded Health Check Probe Timeout",
      "description": "All active dependency probes enforce strict timeouts not exceeding 2000ms. Probes must never block thread execution indefinitely."
    },
    {
      "id": "INV-MON-03",
      "name": "Deterministic Alert Fingerprint Deduplication",
      "description": "Repeated evaluations of an active alert condition match a stable fingerprint and increment occurrence counts on the existing record rather than creating duplicate alert storms."
    },
    {
      "id": "INV-MON-04",
      "name": "Strict Alert State Machine Progression",
      "description": "Alert occurrences transition strictly through FIRING -> ACKNOWLEDGED -> RESOLVED (or FIRING -> RESOLVED), and SUPPRESSED. Manual resolution requires a formal resolution reason."
    },
    {
      "id": "INV-MON-05",
      "name": "Automated Recovery Detection & Verification",
      "description": "When a breached metric returns within acceptable bounds or a service recovers, the active alert occurrence automatically transitions to RESOLVED with timestamp and reason."
    },
    {
      "id": "INV-MON-06",
      "name": "Low Cardinality Metric Tagging",
      "description": "Metric tags and alert dimensions must strictly use normalized route patterns and stable identifiers. Personal data, user IDs, and raw URLs are forbidden."
    },
    {
      "id": "INV-MON-07",
      "name": "Auditor Zero-Mutation Guard",
      "description": "Principals holding ROLE_SUPPORT_AUDITOR or ROLE_SUPPORT_QUALITY_AUDITOR have read-only access to health dashboards and alert history, but are strictly blocked from acknowledging, resolving, suppressing alerts, or modifying rules."
    },
    {
      "id": "INV-MON-08",
      "name": "Idempotent Notification Dispatch",
      "description": "Notifications delivered for alert firing and recovery carry deterministic idempotency keys preventing repeated messaging across consecutive evaluation intervals."
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_21__service_health_monitoring_metrics_alerting.sql` (tables: support_monitored_services, support_alert_rules, support_alert_occurrences, support_alert_lifecycle_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/observability/controller/SupportHealthMonitoringController.java`
  - Endpoints: /api/v1/support/health-monitoring/api/v1/support/health-monitoring, /api/v1/support/health-monitoring/catalog, /api/v1/support/health-monitoring/dashboard/summary, /api/v1/support/health-monitoring/services, /api/v1/support/health-monitoring/services/{serviceId}, /api/v1/support/health-monitoring/services/probe, /api/v1/support/health-monitoring/alerts, /api/v1/support/health-monitoring/alerts/{alertId}, /api/v1/support/health-monitoring/alerts/{alertId}/acknowledge, /api/v1/support/health-monitoring/alerts/{alertId}/resolve, /api/v1/support/health-monitoring/alerts/{alertId}/suppress, /api/v1/support/health-monitoring/alerts/{alertId}/events, /api/v1/support/health-monitoring/rules, /api/v1/support/health-monitoring/rules/{ruleId}, /api/v1/support/health-monitoring/rules/{ruleId}/evaluate
  - Methods: getCatalog, getDashboardSummary, getServices, getService, probeService, registerService, getAlerts, getAlert, acknowledgeAlert, resolveAlert, suppressAlert, getAlertEvents, getRules, getRule, createRule, updateRule, evaluateRule
- `src/main/java/com/hyrrapp/common/observability/entity/SupportAlertLifecycleEventEntity.java`
- `src/main/java/com/hyrrapp/common/observability/entity/SupportAlertOccurrenceEntity.java`
- `src/main/java/com/hyrrapp/common/observability/entity/SupportAlertRuleEntity.java`
- `src/main/java/com/hyrrapp/common/observability/entity/SupportMonitoredServiceEntity.java`
- `src/main/java/com/hyrrapp/common/observability/repository/SupportAlertLifecycleEventRepository.java`
- `src/main/java/com/hyrrapp/common/observability/repository/SupportAlertOccurrenceRepository.java`
- `src/main/java/com/hyrrapp/common/observability/repository/SupportAlertRuleRepository.java`
- `src/main/java/com/hyrrapp/common/observability/repository/SupportMonitoredServiceRepository.java`
- `src/main/java/com/hyrrapp/common/observability/service/impl/SupportAlertManagementServiceImpl.java`
  - Methods: getAllRules, getRule, createRule, updateRule, getAlertOccurrences, getAlertOccurrence, acknowledgeAlert, resolveAlert, suppressAlert, getAlertLifecycleEvents, evaluateRule, computeFingerprint
- `src/main/java/com/hyrrapp/common/observability/service/impl/SupportServiceHealthMonitoringServiceImpl.java`
  - Constants: PROBE_TIMEOUT_SECONDS = 2
  - Methods: getAllMonitoredServices, getMonitoredService, registerService, probeService, getDashboardSummary, getCatalog
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
