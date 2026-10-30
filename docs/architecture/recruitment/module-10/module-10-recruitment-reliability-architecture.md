# HirrApp Module 10 — Recruitment Reliability Architecture

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-recruitment-reliability-architecture.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Software Architect & Distributed Systems Reliability Lead  

---

## 1. Executive Summary & Reliability Philosophy

Enterprise recruitment platforms manage mission-critical business transactions where partial failures, silent data corruption, lost candidate updates, or duplicated offers can directly impact hiring compliance, corporate reputation, and legal liability.

The HirrApp recruitment reliability architecture is governed by four core tenets:
1. **Atomic Local State Transitions:** All entity state changes must be committed atomically within PostgreSQL ACID transaction boundaries; zero multi-phase distributed transactions across databases.
2. **Deterministic Asynchronous Side Effects:** All cross-domain side effects (email notifications, calendar synchronization, search index updates, audit broadcasts) are decoupled from synchronous HTTP requests using the **Transactional Outbox Pattern** (`outbox_events`).
3. **Idempotent End-to-End Delivery:** Every mutating API request requires an idempotency key (`Idempotency-Key` header), and every asynchronous event consumer enforces idempotency via the **Consumer Inbox Pattern** (`consumer_inbox` table).
4. **Graceful Degradation vs. Hard Fail-Safe Boundaries:** Non-essential read operations (analytics summaries, AI screening suggestions) may gracefully degrade or return cached views, while core write operations (application submission, stage move, scorecard submit, offer acceptance) must **fail safely** and report explicit errors to clients.

---

## 2. Evidence-Based Audit of Existing Reliability Mechanisms

Based on code-level inspection of the `careertrack-backend` repository, existing reliability components are audited and classified below:

| Reliability Mechanism | Code Location / Artifact | Classification | Current Behavior & Verified Limitations | Failure Handling & Recommended Action | Downstream Owner |
| :--- | :--- | :---: | :--- | :--- | :---: |
| **Transactional Outbox Service** | `com.hyrrapp.modules.automation.service.TransactionalOutboxService` | `VERIFIED` | Atomically inserts `OutboxEvent` into `outbox_events` in the active database transaction (`Propagation.REQUIRED`). | Limitations: Poller thread saturation under burst load; needs monthly partitioning. | Module 42 |
| **Consumer Inbox Deduplication** | `com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService` | `VERIFIED` | Checks `consumer_inbox` table; suppresses duplicate deliveries via unique constraint `(event_id, consumer_name)`. | Excellent reliability baseline; must be wired to all recruitment event consumers. | Module 43 |
| **API Idempotency Service** | `com.hyrrapp.modules.company.service.IdempotencyService` | `VERIFIED` | Enforces 24-hour request deduplication using SHA-256 fingerprints in `api_idempotency_records`. | Verified in `JobApplicationController`; must be extended across Offers and Interviews. | Module 11, 13 |
| **Database Connection Pool** | `HikariCP` configured in `application.yml` | `VERIFIED` | Default pool size 10 connections. Max lifetime 30 mins; connection timeout 30s. | Risk of pool exhaustion during long-running analytics queries; requires read-replica routing. | Module 11, 37 |
| **Redis Caching & Distributed Locks** | `RedisLockService`, `RedisCacheService` in `com.hyrrapp.config.redis` | `VERIFIED` | Provides Redlock distributed locks (`hirr:lock:...`) and multi-tenant key namespacing. | Failover to in-memory lock during Redis outage creates split-brain risk in multi-node clusters. | Module 11, 41 |
| **HTTP Circuit Breakers & Retries** | `Resilience4j` annotations in communication package | `PARTIALLY VERIFIED` | Circuit breakers present on billing webhook clients; absent on external calendar APIs. | Must add circuit breaker with 3-second timeout on Google/Microsoft calendar synchronization. | Module 20, 21 |
| **Database Migrations** | `src/main/resources/schema.sql` & `db/manual/` | `VERIFIED` | DDL managed via manual SQL migrations (V19 through V90); Flyway configuration present. | Requires strict forward-compatible Expand-and-Contract patterns; no breaking DDL. | Module 11 |
| **Internal Replay Protection** | `ReplayNonceGuard` in `com.hyrrapp.common.communication` | `VERIFIED` | Protects `/internal/**` routes from replayed HTTP requests using time-windowed nonces. | Fully functional; recommended for all future inter-service REST endpoints. | Module 26 |
| **Structured Error Responses** | `CustomErrorController`, `GlobalExceptionHandler` | `PARTIALLY VERIFIED` | Some controllers return `ApiResponse<T>`, others raw entities or Spring default errors. | Standardize all recruitment errors on RFC 7807 Problem Details (`application/problem+json`). | Module 10, 11 |
| **Dead-Letter Queue (DLQ)** | `automation_dlq` table & Kafka DLQ topic | `NOT IMPLEMENTED` | Failed outbox events retry indefinitely up to max attempts, then remain in `FAILED` status. | Implement formal DLQ table with administrative replay API in Module 43. | Module 43 |

---

## 3. Dependency Reliability & Failure Behavior Matrix

The platform relies on several foundational infrastructure dependencies. Each dependency's failure modes, degradation tolerance, and recovery protocols are codified below:

```
+-----------------------------------------------------------------------------------+
| DEPENDENCY RELIABILITY TIERS                                                      |
|                                                                                   |
| TIER 1: CRITICAL (FAIL-CLOSED) ---> PostgreSQL Primary Database                  |
| TIER 2: ESSENTIAL (FAIL-SAFE) ----> Redis (Token Blacklist / Distributed Locks)   |
| TIER 3: DEGRADABLE (FAIL-OPEN) ---> Redis (Read Caches), Analytics Read Replicas  |
| TIER 4: ASYNC DECOUPLED ----------> Email (SMTP/SES), Calendar (Google/Teams)     |
+-----------------------------------------------------------------------------------+
```

| Dependency | Criticality | Primary Failure Modes | Timeout Budget | Retry Strategy | Failure Behavior (Degrade vs Fail-Safe) | Recovery Procedure |
| :--- | :---: | :--- | :---: | :--- | :--- | :--- |
| **PostgreSQL Primary** | **CRITICAL** | Connection pool exhaustion; disk full; deadlock. | 5000ms | 0 retries on writes (fail fast); 1 retry on reads. | **FAIL-SAFE:** Abort transaction; rollback immediately; return HTTP `503 Service Unavailable`. Never corrupt state. | HikariCP auto-reconnects; transactions rolled back cleanly. |
| **Redis Cluster** | **ESSENTIAL** | Network partition; OOM eviction; master failover. | 1500ms | 2 retries (exponential backoff: 100ms, 200ms). | **SPLIT BEHAVIOR:** Fail-closed for Token Blacklist & Locks; Fail-open (bypass to DB) for Entity Caches. | Redis Sentinel/Cluster auto-failover; app clears local in-memory cache. |
| **External Calendar APIs** | **DECOUPLED** | Google/Outlook API 500/503; rate limits; timeout. | 3000ms | 3 retries via Outbox worker with exponential jitter. | **DEGRADE:** Interview is marked `SCHEDULED_OFFLINE`; meeting link generation queued for asynchronous retry. | Background worker polls pending calendar jobs; updates interview with link. |
| **Email / Notification Service**| **DECOUPLED** | SendGrid/SMTP connection timeout; bounce. | 5000ms | 5 retries via Outbox worker (1s, 2s, 4s, 8s, 16s). | **DEGRADE:** In-app state transitions succeed; email delivery retried asynchronously via outbox. | Messages routed to DLQ after 5 attempts; admin alert emitted. |
| **Pre-Hire Vendor API** (Checkr)| **DECOUPLED** | Webhook delivery failure; vendor outage. | 8000ms | Webhook retried by vendor; manual sync poller. | **FAIL-SAFE:** Candidate verification remains `IN_PROGRESS`; application blocked from `HIRED` transition. | Daily reconciliation cron checks pending cases against vendor REST API. |

---

## 4. Current Architecture vs. Target Reliability Architecture

```
CURRENT ARCHITECTURE (Modular Monolith Baseline):
[ HTTP Request ] ---> [ Controller ] ---> [ Service (Local Transaction) ]
                                                |
                            +-------------------+-------------------+
                            |                                       |
                            v                                       v
               [ PostgreSQL Primary DB ]               [ outbox_events table ]
                                                                    |
                                                     [ In-Process Scheduled Poller ]
                                                                    |
                                                                    v
                                                       [ Kafka / Redis Stream ]

TARGET ARCHITECTURE (Independently Deployable Microservices):
[ External Client ] ---> [ API Gateway / Envoy ]
                                |
                    (mTLS + Scoped Service JWT)
                                |
                                v
               [ Core Recruitment Service ]
                     (Own PostgreSQL DB)
                                |
                     [ Transactional Outbox ]
                                |
                     (Debezium CDC Engine)
                                |
                                v
                     [ Kafka Event Bus Cluster ]
                                |
            +-------------------+-------------------+
            |                                       |
            v                                       v
[ Notification Worker ]                 [ Analytics Ingestion Worker ]
(Consumer Inbox Dedup)                  (Read-Model Projector)
```

---

**Next Artifact:** `module-10-end-to-end-workflow-reliability-matrix.md`

