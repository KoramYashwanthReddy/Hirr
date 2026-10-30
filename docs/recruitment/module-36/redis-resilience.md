# Redis Resilience, Fault Tolerance, and Fallback Architecture

## 1. Zero-Downtime Resilience Philosophy

Redis is treated as an **optional, non-blocking accelerator**, never a single point of failure (SPOF) for recruitment operations:

```
                  ┌──────────────────────┐
                  │ Client Read Request  │
                  └──────────┬───────────┘
                             │
                  ┌──────────▼───────────┐
                  │  Is Redis Healthy?   │
                  └────┬────────────┬────┘
                   YES │            │ NO / Circuit Open
                       │            │
            ┌──────────▼──────┐     │
            │  Redis GET(key) │     │
            └────┬────────────┘     │
         Success │    Failure       │
                 ▼       │          │
           [Cache Hit]   └────►─────┴──────────┐
                                               ▼
                                  ┌───────────────────────────┐
                                  │ PostgreSQL Primary Query  │
                                  │ (Authoritative Fallback)  │
                                  └───────────────────────────┘
```

## 2. Failure Scenarios and Mitigations

| Failure Scenario | Observed Symptom | System Behavior | Recovery Time |
|---|---|---|---|
| **Redis Down on Startup** | Connection refused | `validateConnection=false` in Lettuce allows application to start cleanly with `NoOpCacheService` | Instant (0 ms) |
| **Mid-flight Connection Loss** | Socket timeout (2,000ms) | Circuit breaker opens, fast-failing subsequent cache calls for 10s cooldown | 2,000ms once, then 0ms |
| **Cache Data Corruption** | JSON deserialization exception | Corrupted entry evicted, request falls back to DB loader | $< 5\text{ ms}$ |
| **Redis OOM / Memory Pressure** | Write error on `SET` | Error logged, read proceeds directly with fresh DB value | Instant |

## 3. Database Protection During Redis Outage

To prevent falling back to PostgreSQL from causing connection-pool saturation:
- HikariCP max pool is bounded to 20 connections with a 30s connection timeout.
- Composite indexes (Section 99) ensure fallback queries run in $< 10\text{ ms}$ rather than full table scans.

