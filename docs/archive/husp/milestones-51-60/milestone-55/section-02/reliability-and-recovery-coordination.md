# Module 55 — Reliability and Recovery Coordination

## 1. Interaction Between Reliability Monitoring and Recovery Mechanisms
Operational recovery mechanisms must interact safely with live monitoring without inducing secondary failure modes:

1. **Throttled Automated Retries (`SearchRetryExecutor`)**:
   - Retries against recovering dependencies must employ exponential backoff with jitter to prevent the "thundering herd" effect.
   - Bounded at maximum 3 retry attempts before shedding load.

2. **Circuit Breaker Coordination (`SearchCircuitBreaker`)**:
   - When OpenSearch or database dependencies fail, circuit breakers trip to `OPEN`, immediately returning cached or degraded responses without hammering downstream sockets.
   - Half-Open state carefully allows trial requests (e.g. 1 per second) to verify recovery before full traffic resumption.

3. **Bulkhead Permit Protection (`SearchCapacityGovernor`)**:
   - Concurrency bounds prevent a sudden surge of retried queries from consuming all JVM thread pool capacity.

---

## 2. Preventing Cascading Failures during Recovery
* **Dependency Health Verification Before Cache Rewarming**:
  Before triggering cache rewarming (`/api/v1/search/admin/cache/warm`), `SearchPlatformHealthIndicator` must report OpenSearch and PostgreSQL as fully healthy to avoid swamping freshly restarted nodes.
* **Controlled CDC Event Replay**:
  When recovering from a Kafka consumer outage, `SearchIngestionWorker` must process accumulated lag in controlled batch sizes (50 documents per bulk request) rather than unbounded bulk writes.
* **Tombstone Preservation During Index Rebuilding**:
  When executing full index reconstruction from PostgreSQL, the rebuild pipeline must consult `SearchTombstoneRepository` to guarantee that previously deleted candidate profiles or purged tenant records are never resurrected.

