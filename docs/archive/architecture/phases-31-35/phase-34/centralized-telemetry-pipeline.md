# HirrApp Module 34 — Centralized Telemetry Pipeline

## 1. Pipeline Architecture

HirrApp's centralized telemetry pipeline aggregates logs, distributed traces, and low-cardinality metrics into a coherent observability stream that feeds both internal super admin dashboards and external monitoring stacks (Prometheus, OpenTelemetry Collector, Grafana Tempo, Loki, VictoriaMetrics).

```mermaid
flowchart TD
    subgraph AppInstances["HirrApp Service Cluster"]
        A1["HirrApp Pod / Instance 1"]
        A2["HirrApp Pod / Instance 2"]
    end

    subgraph CollectionLayer["Telemetry Collection Layer"]
        Filter["CorrelationFilter & Tracer"]
        Mdc["SLF4J MDC Logging Layer"]
        Metrics["Micrometer MeterRegistry"]
    end

    subgraph TransportLayer["Exporters & Endpoints"]
        ActuatorProm["/actuator/prometheus"]
        OtlpExport["OTLP/HTTP Span Exporter"]
        JsonLogs["JSON Logback Appender"]
        AdminRest["/api/v1/observability/*"]
    end

    subgraph DownstreamAPM["External APM & Storage"]
        PromServer["Prometheus / VictoriaMetrics"]
        OtelColl["OpenTelemetry Collector"]
        Loki["Grafana Loki / Elasticsearch"]
        Grafana["Grafana Dashboards"]
    end

    AppInstances --> CollectionLayer
    CollectionLayer --> TransportLayer
    ActuatorProm -->|Pull Scrape 15s| PromServer
    OtlpExport -->|Push Spans 5s| OtelColl
    JsonLogs -->|Log Shipping / FluentBit| Loki
    PromServer --> Grafana
    OtelColl --> Grafana
    Loki --> Grafana
    TransportLayer -->|Real-time Query| AdminRest
    AdminRest --> SuperAdminUI["Super Admin Observability Console"]
```

---

## 2. Ingestion & Transport Specifications

### 2.1 Metrics Ingestion
- **Protocol**: HTTP GET pull scraping.
- **Scrape Interval**: Recommended 15 seconds.
- **Port**: Default application port (`8080`) or dedicated management port.
- **Authentication**: Protected by Spring Security (`ADMIN` or `SUPER_ADMIN` role, or dedicated scraper token).

### 2.2 Trace Ingestion
- **Protocol**: HTTP/JSON POST over OTLP (`/v1/traces`).
- **Batching**: Spans are collected in an asynchronous memory buffer and flushed every 5 seconds or upon reaching 512 spans.
- **Timeout**: 3000ms connect timeout; spans dropped gracefully on collector failure without crashing host request threads.

### 2.3 Log Ingestion
- **Protocol**: Standard out (`stdout`) formatted as single-line JSON.
- **Log Shipper**: Compatible with FluentBit, Vector, Promtail, or Logstash daemonsets.
- **Enriched Labels**: Every line contains `traceId`, `spanId`, `service`, `env`, and `level` as indexed search fields.

