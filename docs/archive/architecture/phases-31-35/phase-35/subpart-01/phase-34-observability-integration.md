# Module 35 — Module 34 Observability Integration Architecture

## 1. Overview
Module 35 builds directly upon the telemetry foundation created in Module 34 (Centralized Observability, Distributed Tracing, Metrics, Logs, Correlation IDs & Alerting). This document details how operational incident handling, automated alert ingestion, and distributed trace context propagation integrate seamlessly between both modules.

---

## 2. Alert-to-Incident Correlation Pipeline
When an SLO or threshold alert fires in Module 34 (`AlertEvaluationEngine`), it emits an `AlertEvent`. Module 35 exposes `createIncidentFromAlert(...)` to ingest these telemetry events directly:

```java
public AdminIncidentDto createIncidentFromAlert(
        String alertId, String title, String severityStr,
        String affectedService, String correlationId, String traceId,
        String reporterEmail) {
    
    IncidentSeverity severity = mapAlertSeverity(severityStr);
    IncidentCategory category = mapAlertCategory(affectedService);
    
    CreateIncidentRequest req = CreateIncidentRequest.builder()
            .title(title)
            .description("Automated operational incident generated from Module 34 Alert Rule: " + alertId)
            .severity(severity)
            .category(category)
            .affectedService(affectedService)
            .linkedAlertId(alertId)
            .build();
            
    return createIncident(req, reporterEmail, correlationId, traceId);
}
```

### Severity Mapping Invariant:
- `AlertSeverity.CRITICAL` &rarr; `IncidentSeverity.SEV_1_CRITICAL`
- `AlertSeverity.WARNING` &rarr; `IncidentSeverity.SEV_2_HIGH`
- `AlertSeverity.INFO` &rarr; `IncidentSeverity.SEV_4_LOW`

---

## 3. Distributed Tracing & W3C TraceContext
All administrative operations executed through the Super Admin UI or REST controllers extract `X-Correlation-ID` and W3C `traceparent` headers. These trace identifiers are persisted in `admin_incidents.correlation_id` and `admin_incidents.trace_id`, enabling one-click drill-down from an operational incident ticket directly into the distributed trace spans captured by Module 34's `InMemorySpanExporter`.

