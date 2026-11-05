# HUSP Module 48 — Dependency Failure Handling

## 1. Overview

HUSP interacts with four major external systems: OpenSearch, PostgreSQL, Redis, and Kafka. Each system possesses distinct failure semantics, data consistency requirements, and fallback behaviors. This document details the resilience implementation for each dependency.

---

## 2. OpenSearch Failure Handling

OpenSearch serves as the derived, read-optimized search index.
- **Connection Refusal**: Caught as `IOException` / `ConnectException`. Retried up to 3 times with exponential backoff and jitter. If cluster remains offline, trips `SearchCircuitBreaker` and falls back to `LocalProjectionSearchEngine` (PostgreSQL JPA projections) for supported domains (Job, Company, Candidate).
- **Socket / Query Timeout**: Caught as `SocketTimeoutException`. Bounded retries executed if within deadline budget. If exhausted, throws `SearchExecutionUnavailableException` and records `errors.timeout`.
- **Engine Rejections (429 / 503)**: Classified as `TRANSIENT_RESOURCE_BUSY`. Retried with jitter.
- **Zero Result vs Infrastructure Error**: An empty search response (`hits: []`) with 0 matches returns HTTP 200 with `status: SUCCESS`, `totalCount: 0`, and `items: []`. A cluster failure or socket timeout returns HTTP 503 `SearchExecutionUnavailableException`. The platform **never** masks an engine failure as 0 search matches.

---

## 3. PostgreSQL Database Failure Handling

PostgreSQL represents the authoritative system of record.
- **Connection Pool Exhaustion**: HikariCP acquisition timeout clamped to 3,000ms. If pool is saturated, throws `SQLTransientConnectionException`, classified as `TRANSIENT_RESOURCE_BUSY`.
- **Authoritative Integrity**: Write transactions during indexing backfill or CDC event processing execute with explicit transaction boundaries (`@Transactional`). If the database transaction fails, changes roll back and the Kafka offset is not committed.
- **Non-Idempotent Safeguards**: Database mutations are never blindly retried across network partitions without aggregate version validation.

---

## 4. Redis and Distributed Cache Failure Handling

Redis provides the L2 shared distributed cache.
- **Connection Refusal / Timeout**: In `DualTierSearchCacheManager`, all Redis read and write operations (`opsForValue().get()`, `opsForValue().set()`) are isolated in dedicated `try-catch` blocks.
- **Non-Blocking L1 Fallback**: If Redis throws `RedisConnectionFailureException`, `QueryTimeoutException`, or Jedis/Lettuce exceptions:
  - The failure is logged at WARN/DEBUG.
  - Telemetry metric `cache.l2.fallback` is incremented.
  - The request continues seamlessly by reading from L1 (Caffeine in-memory) or hitting the authoritative source.
  - **Zero user search requests are dropped due to Redis outages.**
- **Cache Invalidation Resilience**: If Redis eviction fails during entity update, eviction is recorded as degraded and local L1 cache keys are immediately purged.

---

## 5. Summary Dependency Invariants

| Dependency | System Role | Primary Resilience Pattern | Fallback Target | Authoritative Data Risk |
| :--- | :--- | :--- | :--- | :--- |
| **OpenSearch** | Derived Read Engine | Circuit Breaker, Bounded Retry, Bulkhead | LocalProjectionEngine / Partial Results | None (authoritative in DB) |
| **PostgreSQL** | Authoritative System of Record | Connection pool budgeting, Transaction rollback | Fail-fast (HTTP 503) | None (ACID transactions) |
| **Redis** | L2 Cache (Read-through) | Non-blocking bypass, Exception suppression | L1 Caffeine & Database | None (TTL & envelope validation) |
| **Kafka** | CDC Event Bus | Dead-letter routing, Tombstone suppression | `.dlt` quarantine | None (CDC outbox replayable) |

