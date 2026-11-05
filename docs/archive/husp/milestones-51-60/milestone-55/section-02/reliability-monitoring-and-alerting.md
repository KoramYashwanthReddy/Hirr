# Module 55 — Reliability Monitoring and Alerting Architecture

## 1. Multi-Tier Telemetry Architecture

```mermaid
flowchart LR
    subgraph SearchApp [hyrrapp-search-service]
        MetricsCollector[SearchOperationMetrics]
        SloEngine[SearchReliabilityService]
        HealthIndicator[SearchPlatformHealthIndicator]
    end

    subgraph MonitoringEndpoints [HTTP Telemetry Interfaces]
        ActuatorHealth[/actuator/health]
        PrometheusEndpoint[/actuator/prometheus]
        SloAssessment[/api/v1/search/admin/reliability/assessment]
    end

    subgraph TelemetryCollectors [External Observability Agents]
        PrometheusServer[Prometheus Scraper]
        Loki[Loki / Fluentd Log Aggregator]
    end

    MetricsCollector --> PrometheusEndpoint
    SloEngine --> SloAssessment
    HealthIndicator --> ActuatorHealth

    PrometheusEndpoint --> PrometheusServer
    PrometheusServer --> Grafana[Grafana Operational Dashboards]
    PrometheusServer --> Alertmanager[Prometheus Alertmanager]
```

---

## 2. Standardized Search Alert Catalog

| Alert Rule Name | Metric Expression / Trigger | Evaluation Window | Severity | Actionable Triage Steps |
|---|---|---|---|---|
| `SearchHighErrorRate` | Rate of `husp.search.requests{status="error"}` / total requests $> 5\%$ | 3 minutes | **SEV-2** | Check OpenSearch node connectivity, inspect database connection pool |
| `SearchLatencyDegraded` | `husp.search.duration{quantile="0.95"}` $> 500\text{ ms}$ | 5 minutes | **SEV-2** | Inspect slow search queries; verify Redis cache hit rate |
| `OpenSearchClusterRed` | `SearchPlatformHealthIndicator` reports OpenSearch `RED` | 1 minute | **SEV-1** | Check unassigned shards; verify disk storage volume; restart failed node |
| `PostgresConnectionExhausted`| HikariCP `ActiveConnections` $\ge 90\%$ capacity | 2 minutes | **SEV-2** | Check for connection leaks or long-running transactions |
| `KafkaConsumerLagCritical`| `SearchIngestionWorker` lag $> 1,000$ messages | 5 minutes | **SEV-3** | Scale ingestion consumer pods; check for poison pills in DLT |
| `CrossTenantIsolationViolation`| `TenantIsolationValidator` records cross-tenant attempt | Immediate | **SEV-1** | Critical security triage; block offending token; audit query logs |
| `BulkheadSaturationShedding`| Rate of `husp.search.bulkhead.rejections` $> 10$ req/s | 2 minutes | **SEV-2** | Inspect sudden query volume surge; evaluate horizontal scale-out |

---

## 3. Telemetry Cardinality & Security Governance
- All metrics strictly sanitize tag values using bounded sets in `SearchOperationMetrics`.
- Telemetry endpoints (`/assessment`, `/summary`) are protected by Spring Security requiring `ROLE_ADMIN` or `ROLE_SUPERADMIN`.
- Unauthenticated access returns HTTP 401.

