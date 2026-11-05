# HUSP Module 48 — Timeout and Cancellation Review

## 1. Executive Summary

Timeout management in distributed search systems is critical to prevent cascading resource exhaustion, thread starvation, and connection pool depletion. This document reviews the multi-tier timeout hierarchy across all HUSP search dependencies, evaluating OpenSearch, PostgreSQL, Redis, Kafka, and overall request orchestration budgets.

---

## 2. Multi-Tier Timeout Hierarchy

| Tier / Component | Metric / Setting | Configured Value | Default Fallback | Rationale & Failure Behavior |
| :--- | :--- | :--- | :--- | :--- |
| **API Gateway** | `server.connection-timeout` | `10,000 ms` | `10s` | Maximum time allowed for client HTTP interaction before reverse-proxy cutoff. |
| **Search Service Shutdown** | `spring.lifecycle.timeout-per-shutdown-phase` | `30s` | `30s` | Graceful shutdown allowance to finish in-flight requests before SIGKILL. |
| **Unified Orchestration Budget** | `SearchExecutionPlan.totalOrchestrationBudgetMs` | `2,500 ms` | `2.5s` | Hard orchestration deadline. If exceeded before dispatching a domain, remaining domains transition to `TIMED_OUT`. |
| **Per-Domain Search Timeout** | `DomainExecutionPlan.timeoutMs` | `500 ms – 1,500 ms` | `1.0s` | Domain-specific budget based on complexity score. Enforced by query planner. |
| **OpenSearch Socket Timeout** | `hyrrapp.search.opensearch.socket-timeout-ms` | `5,000 ms` | `5.0s` | Low-level HTTP client read timeout communicating with OpenSearch cluster. |
| **OpenSearch Connect Timeout** | `hyrrapp.search.opensearch.connection-timeout-ms` | `3,000 ms` | `3.0s` | Low-level TCP connect timeout to OpenSearch nodes. |
| **Database Pool Acquisition** | `spring.datasource.hikari.connection-timeout` | `3,000 ms` | `30s` (Default overridden to 3s) | HikariCP pool connection wait ceiling. Avoids queue piling during database saturation. |
| **Redis Command Timeout** | `spring.data.redis.timeout` | `500 ms` | `500ms` | Fast Redis command timeout. Ensures L2 cache misses/stalls quickly degrade to L1 / source. |
| **Bulkhead Acquire Timeout** | `hyrrapp.search.resilience.bulkhead.acquire-timeout-ms` | `100 ms` | `100ms` | Maximum queue wait for concurrency permit before fast-fail rejection. |

---

## 3. Orchestration Timeout Enforcement in DefaultUnifiedSearchExecutionAdapter

In `DefaultUnifiedSearchExecutionAdapter`:
1. Orchestration start timestamp recorded at request entry:
   `long orchestrationStartNanos = System.nanoTime();`
2. Before dispatching each subsequent domain plan:
   ```java
   long elapsedOrchestrationMs = elapsedMs(orchestrationStartNanos);
   if (successfulDomainCount > 0 && elapsedOrchestrationMs >= executionPlan.getTotalOrchestrationBudgetMs()) {
       nonSuccessDomainCount++;
       domainOutcomes.put(typeCode, DomainExecutionSummary.builder()
               .entityType(typeCode)
               .state(DomainExecutionState.TIMED_OUT)
               .returnedCount(0)
               .durationMs(0L)
               .diagnosticMessage("Orchestration time budget exceeded before executing domain")
               .build());
       continue;
   }
   ```
3. Outcome: The caller receives a `PARTIAL_SUCCESS` response containing the results from already executed domains, while subsequent domains are cleanly marked `TIMED_OUT` without dropping the whole search response.

---

## 4. Cancellation and Asynchronous Task Interruption

- All sleep intervals in `SearchRetryExecutor` catch `InterruptedException`, restore `Thread.currentThread().interrupt()`, and immediately abort execution.
- Bulkhead semaphore acquisition respects thread interruption, releasing permits cleanly if cancelled.
- Kafka consumer event processing enforces bounded poll timeouts (`max-poll-records: 50`) to avoid consumer group heart-beat eviction during heavy processing.

