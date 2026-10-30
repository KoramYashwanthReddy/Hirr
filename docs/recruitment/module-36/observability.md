# Observability, Metrics, and Telemetry

## 1. Micrometer Cache Instrumentation

Module 36 records low-cardinality telemetry through `RedisCacheObservabilityMetrics`:

| Metric Name | Type | Tags | Purpose |
|---|---|---|---|
| `hyrrapp.cache.requests.total` | Counter | `cache=recruitment`, `result=hit\|miss\|bypass\|error` | Tracks cache hit/miss ratio and bypass frequency |
| `hyrrapp.cache.operations.duration` | Timer | `cache=recruitment`, `operation=get_hit\|get_miss` | Measures Redis latency vs PostgreSQL fallback |
| `hyrrapp.cache.invalidations.total` | Counter | `cache=recruitment_tenant\|recruitment_job`, `status=success\|failure` | Tracks event-driven invalidation throughput |

## 2. Cardinality Governance
- Metric tags are strictly bounded to static enum strings (`hit`, `miss`, `bypass`, `error`).
- Tenant IDs, user IDs, and raw cache keys are **never** used as metric tags, completely eliminating Prometheus time-series explosion risks.

## 3. Structured Logging
- Cache hits/misses log at `DEBUG` level.
- Transient Redis connection errors log throttled warnings at `WARN` level with 30-second deduplication cooldowns.

