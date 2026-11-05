# HirrApp Unified Search Platform (HUSP) — Module 72
## Automated Search Alerts Specification

### 1. Alert Frequency & Scheduling Tiers

Module 72 supports four deterministic alert execution frequencies:

| Alert Frequency | Evaluation Cadence | Next Run Formula |
|---|---|---|
| `EVERY_15_MINUTES` | Evaluated every 15 minutes | `NOW() + 15 minutes` |
| `HOURLY` | Evaluated at top of hour | `NOW() + 1 hour` |
| `DAILY` | Evaluated once every 24 hours | `NOW() + 1 day` |
| `WEEKLY` | Evaluated once every 7 days | `NOW() + 7 days` |

### 2. Distributed Execution & Concurrency

In clustered microservice environments (monolith or `hyrrapp-search-service`), multiple worker nodes run background schedulers simultaneously.

To guarantee single-instance execution:
1. **Redis Distributed Lock**:
   - Key: `husp:alert:lock:{savedSearchId}`
   - TTL: 5 minutes (`LOCK_TTL`)
   - Implemented via `redisTemplate.opsForValue().setIfAbsent(lockKey, "LOCKED", 5, TimeUnit.MINUTES)`.
   - If lock is held by another worker instance, the evaluation is cleanly skipped for this tick.
2. **Scheduler Sweep**:
   - `SearchAlertScheduler` runs at fixed rate (default 60 seconds).
   - Queries `savedSearchRepository.findDueAlerts(LocalDateTime.now(), PageRequest.of(0, 50))`.
   - Iterates through due alerts, executing `evaluateAlert(savedSearchId, null)` within try-catch boundaries.
   - Automatically re-schedules `next_execution_at` on both success and handled failure.
3. **Graceful Degradation**:
   - If Redis is unavailable or unconfigured, evaluation proceeds with local concurrency protections.

