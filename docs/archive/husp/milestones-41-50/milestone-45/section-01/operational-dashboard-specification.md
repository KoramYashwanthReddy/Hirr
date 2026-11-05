# Module 45 — Operational Dashboard Specification

## 1. Overview

This specification describes the administrative observability dashboard APIs and visualization layouts designed for Site Reliability Engineers (SREs), system operators, and platform administrators.

## 2. Admin Observability Endpoints

All endpoints are registered under `/api/v1/search/admin/observability` and secured via Spring Security:
`@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")`.

### 2.1 Operational Summary (`GET /api/v1/search/admin/observability/summary`)
Returns aggregated operational health, request volumes by domain and status, cache hit rates, ingestion counts, and active tombstones.

#### Response Schema (`200 OK`)
```json
{
  "success": true,
  "message": "Operational observability summary retrieved successfully",
  "data": {
    "timestamp": "2026-11-02T06:11:42.841",
    "status": "HEALTHY",
    "totalRequests": 1420,
    "requestsByDomain": {
      "job": 820,
      "company": 240,
      "candidate": 310,
      "facet": 50
    },
    "requestsByStatus": {
      "success": 1390,
      "empty": 25,
      "error": 5
    },
    "cacheMetrics": {
      "hits": 3120,
      "misses": 410,
      "hitRate": 0.8838,
      "l1Size": 85,
      "fallbacks": 0,
      "evictions": 32
    },
    "ingestionMetrics": {
      "received": 1450,
      "indexed": 1448,
      "deleted": 2
    },
    "activeTombstonesCount": 14,
    "componentHealth": {
      "overall": "UP",
      "searchCapability": "ACTIVE",
      "opensearchIntegration": "HEALTHY",
      "cacheTier": "CONNECTED",
      "ingestionPipeline": "ACTIVE",
      "activeJobProjections": 1250
    }
  }
}
```

### 2.2 Metric Catalog (`GET /api/v1/search/admin/observability/catalog`)
Returns the complete list of emitted Micrometer metrics, allowed tags, types, and descriptions for integration into Grafana or external dashboards.

### 2.3 Telemetry Reset (`POST /api/v1/search/admin/observability/reset`)
Privileged maintenance action allowing operators to clear local in-memory counters during maintenance or benchmarking windows.

---

## 3. Recommended Grafana Dashboard Panels

```mermaid
graph TD
    subgraph Row 1: Executive Search Health
        P1["Search Platform Status (Gauge: UP/DEGRADED)"]
        P2["Total Search Traffic (Rate per Second)"]
        P3["P95 & P99 Latency (ms)"]
        P4["Search Error Rate (% of total)"]
    end

    subgraph Row 2: Search Request Distributions
        P5["Traffic by Domain (Stacked Bar: job, candidate, company, facet)"]
        P6["Request Outcome Breakdown (Pie: success, empty, error)"]
        P7["Result Count Distribution (Histogram)"]
    end

    subgraph Row 3: Cache Performance
        P8["Cache Hit Ratio (% over time)"]
        P9["L1 vs L2 Hit Distribution (Line chart)"]
        P10["Redis Fallbacks / Failures (Counter alert)"]
    end

    subgraph Row 4: Ingestion and Deletion
        P11["Kafka Ingestion Lag & Throughput"]
        P12["Anti-Resurrection Tombstones Count"]
        P13["Privacy Purge Latency (Timer)"]
    end
```

## 4. Alerting Thresholds (PromQL)

| Alert Name | PromQL Expression | Severity | Description |
|---|---|---|---|
| SearchHighErrorRate | `sum(rate(husp_search_requests_total{status="error"}[5m])) / sum(rate(husp_search_requests_total[5m])) > 0.02` | Critical | Error rate exceeds 2% over a 5-minute window |
| SearchHighP95Latency | `histogram_quantile(0.95, sum(rate(husp_search_duration_seconds_bucket[5m])) by (le)) > 0.25` | Warning | P95 latency exceeds 250 milliseconds |
| CacheRedisFallbackActive | `increase(husp_search_cache_operations_total{outcome="fallback"}[5m]) > 10` | Warning | Redis unavailable; traffic serving via L1 local fallback |
| IngestionDLTSpike | `increase(husp_search_errors_total{category="event_processing_error"}[5m]) > 0` | Warning | Ingestion encountered poison pill routed to dead-letter queue |

