# Cache TTL Policy and Stampede Prevention

## 1. Explicit Expiration Policies

To ensure data freshness and avoid memory accumulation, every cached entry defines a mandatory, bounded TTL:

| Cache Domain | Base TTL | Jitter Range | Business Rationale |
|---|---|---|---|
| Recruiter Summary | 120s | 108s – 132s | High read frequency during active sourcing; 2-minute latency acceptable |
| Funnel Analytics | 180s | 162s – 198s | Multi-stage transitions are aggregated; 3-minute freshness aligns with SLA |
| Operational Metrics | 60s | 54s – 66s | Workload triage and aging buckets require 1-minute freshness |
| Duration Percentiles | 300s | 270s – 330s | Statistical milestone percentiles change slowly over multi-day windows |
| Job Overview | 300s | 270s – 330s | Job descriptions and requirements are rarely mutated post-publication |

## 2. Bounded Jitter Implementation

Synchronized expiration of keys populated at the same instant (e.g. at the start of a business day) can trigger a **Cache Stampede** (simultaneous database queries).

`RecruitmentCacheTtlPolicy.computeJitteredTtl(baseTtl)` introduces a bounded random factor between 0.90 and 1.10:

```java
public long computeJitteredTtl(long baseTtlSeconds) {
    if (baseTtlSeconds <= 10) return Math.max(baseTtlSeconds, 5L);
    double jitterFactor = 0.90 + (ThreadLocalRandom.current().nextDouble() * 0.20);
    return Math.max(Math.round(baseTtlSeconds * jitterFactor), 10L);
}
```

