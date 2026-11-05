# Module 37 — Observability and Alerting

## 1. Overview

Effective caching observability requires bounded-cardinality metrics, health checks, and alerting thresholds. Unregulated metric tags (e.g. tagging metrics with raw cache keys or UUIDs) cause memory leaks in Prometheus and metric scraping timeouts.

This document details the Micrometer metrics instrumentation and SRE alert thresholds defined in Module 37.

---

## 2. Micrometer Metrics Registry

All cache telemetry is managed through `RedisCacheObservabilityMetrics` with strictly sanitized tags:

| Metric Name | Type | Description | Tags |
|:---|:---|:---|:---|
| `hyrrapp.cache.requests.total` | Counter | Total cache read requests partitioned by outcome | `cache` (namespace), `result` (`HIT`, `MISS`, `FALLBACK`, `HIT_NEGATIVE`) |
| `hyrrapp.cache.operations.duration` | Timer | Latency distribution of cache operations | `cache` (namespace), `operation` (`get`, `set`, `delete`) |
| `hyrrapp.cache.invalidations.total` | Counter | Total cache invalidation operations | `cache` (namespace), `status` (`COMPLETED`, `FAILED`, `SUPPRESSED`) |
| `hyrrapp.cache.stale.suppressed.total` | Counter | Total stale cache hits suppressed by read-after-write engine | `cache` (namespace) |

### Tag Sanitization Rules:
- Tag values are normalized to bounded names (e.g. `hirr:recruitment:v1`, `hirr:billing:v1`).
- Dynamic identifiers, candidate IDs, or raw emails are **never** included in metric tags.

---

## 3. SRE Alerting Thresholds

```mermaid
graph LR
    subgraph Alert Conditions
        M1[Hit Ratio < 70% over 15m] --> A1[Warning: Cache Inefficiency]
        M2[PostgreSQL Fallback Rate > 5% over 5m] --> A2[Critical: Redis Degraded]
        M3[Failed Invalidations > 10 in 1h] --> A3[Warning: Cache Desynchronization]
        M4[Circuit Breaker Trips > 3 in 10m] --> A4[Critical: Redis Outage]
    end
```

### Alert Runbooks:
1. **RedisDegraded (Critical)**:
   - *Condition*: `rate(hyrrapp.cache.requests.total{result="FALLBACK"}[5m]) > 0.05`
   - *Action*: Check Redis cluster health, CPU, memory, and network connectivity on port 6379. Verify PostgreSQL connection pool utilization.
2. **CacheDesynchronization (Warning)**:
   - *Condition*: `increase(distributed_cache_invalidation_events{status="FAILED"}[1h]) > 10`
   - *Action*: Inspect failed invalidations in Super Admin Cache Dashboard (`/app/superadmin/cache/`). Execute bulk retry.

