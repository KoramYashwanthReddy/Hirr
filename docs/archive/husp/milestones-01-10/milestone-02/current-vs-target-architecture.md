# Hirr Unified Search Platform (HUSP) — Module 02: Current vs. Target Architecture

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_CURRENT_VS_TARGET_ARCHITECTURE.md`

---

## 2. Comparative Architectural Breakdown

| Architectural Dimension | Current As-Is State (Module 01 Audit) | Target To-Be State (HUSP Roadmap) | Architectural Rationale & Benefit |
|---|---|---|---|
| **Primary Search Engine** | PostgreSQL 16 relational tables (`job_postings`, `user_profiles`, `companies`, `skills`). | **OpenSearch 2.x** distributed cluster with specialized inverted indexes, edge n-gram analyzers, and BM25 ranking. | Eliminates table scans on PostgreSQL; provides sub-50ms full-text retrieval, typo tolerance, and field boosting. |
| **Search Query Mechanism** | Spring Data JPA `Specification` compiling to SQL `ILIKE '%query%'` wildcard filters. | OpenSearch multi-match query builder (`title^4`, `skills^3`, `company^2`, `description^1`) with fuzzy matching. | Drastic query latency reduction; relevance scoring that ranks high-signal fields above low-signal body text. |
| **Facet Counting & Aggregations** | Sequential `COUNT(DISTINCT ...)` queries against primary transactional tables in PostgreSQL. | Native OpenSearch aggregation buckets (`terms`, `range`, `histogram`) executed in a single query roundtrip. | Eliminates database connection pool exhaustion and offloads analytical aggregation load from OLTP. |
| **Data Storage Model** | Direct querying of authoritative OLTP entity tables. | Dedicated non-authoritative read-model projections (`JobSearchDocument`, `CandidateSearchDocument`). | Strict decoupling; search schema is optimized for retrieval without impacting transactional entity structures. |
| **Data Synchronization** | Synchronous relational queries against live OLTP database. | Asynchronous event-driven pipeline via **Transactional Outbox + Apache Kafka** (KRaft mode). | Transactional commits in PostgreSQL are completely unblocked by search indexing; guaranteed eventual consistency (SLA <= 2.0s). |
| **Candidate Privacy & PII** | Queries `UserProfile` and `User` directly; risk of leaking email, phone, and address via DTO bugs. | Strict projection-level exclusion; sensitive PII fields are physically excluded from candidate search documents. | Cryptographic and structural defense against regulatory privacy breaches (GDPR, DPDP, CCPA). |
| **Caching Layer** | Disabled by default (`spring.cache.type: none`). In-memory maps used only for session/auth. | Multi-tier **Redis 7** caching with deterministic tenant-scoped keys and stampede mutex locks. | Protects OpenSearch from duplicate query load; provides sub-10ms response times for popular queries. |
| **Frontend Architecture** | Fragmented search logic duplicated across `topbar.js`, `search.js`, and `jobs.js`. | Unified **Vanilla JavaScript Search Client SDK** (`husp-search-client.js`) and WAI-ARIA combobox component. | Reusable client architecture, shared state, zero third-party UI framework dependencies, full WCAG 2.1 compliance. |
| **Operational Resilience** | Single point of failure: slow search queries directly degrade recruitment workflow transactions. | Dual-engine design: OpenSearch cluster backed by local in-memory/relational projection fallback engine. | Zero-downtime search during OpenSearch cluster maintenance; unblocked local developer workflows. |
| **Observability** | Generic Spring Boot Actuator endpoints; no search query latency or indexing lag metrics. | Dedicated Micrometer meters (`search.query.latency`, `search.indexing.lag`) with Prometheus alerting. | Proactive detection of query degradation, consumer backlog, and cache invalidation failures. |

---

## 3. Current Architecture Diagram (As-Is)

```
[ Browser / Vanilla JS ]
        |
        | (Synchronous HTTP REST)
        v
[ HirrApp Core Monolith (Port 8080) ]
        |
        +---> [ JobSearchController / CandidateSearchController ]
        |           |
        |           v
        |     [ JobSearchSpecification (SQL LIKE '%term%') ]
        |           |
        |           v
        +---> [ PostgreSQL 16 (Port 5432) ]
              - job_postings (Full Table Scan)
              - user_profiles (Full Table Scan + Direct PII exposure risk)
              - companies (Full Table Scan)
              - COUNT(DISTINCT ...) queries for facet filters
```

*Deficiencies*: Severe database resource contention, lack of typo tolerance, potential PII leakage, and absence of full-text relevance ranking.

---

## 4. Target Architecture Diagram (To-Be)

```
[ Browser / Vanilla JS (frontend/app/common/search/) ]
        |
        | (W3C Traced HTTPS)
        v
[ Edge Gateway: hyrrapp-gateway (Port 8080) ]
  - Header Sanitization & Rate Limiting
  - Route: /api/v1/search/**
        |
        v
[ Search Service: hyrrapp-search-service (Port 8088) ]
  - SearchController & QueryOrchestrator
  - Security & Tenant-Context Verification
        |
        +-----------------------------------+
        |                                   |
  (Cache Hit: <10ms)               (Cache Miss: <50ms)
        v                                   v
[ Redis 7 Caching ]               [ OpenSearch 2.x Cluster (Port 9200) ]
                                    - husp_jobs_v1 (Inverted Index)
                                    - husp_companies_v1 (Inverted Index)
                                    - husp_candidates_v1 (PII-Masked Index)
                                            ^
                                            | (Bulk / Event Updates)
                                  [ Indexing Consumer Worker ]
                                            ^
                                            | (Kafka Topic: search-domain-events)
                                  [ Apache Kafka 7.6 (Port 9094) ]
                                            ^
                                            | (CDC / Outbox Relay)
                                  [ Transactional Outbox ]
                                            ^
                                            | (Atomic DB Transaction)
                                  [ PostgreSQL 16 Master (Port 5432) ]
                                    - Canonical Entity Tables
```

---

## 5. Phased Evolution & Migration Strategy

To transition safely without disrupting existing recruitment workflows, HUSP executes across five transitional phases:

```
+----------------------------------------------------------------------------------------------------+
|                                    TRANSITIONAL CUTOVER PHASES                                     |
+----------------------------------------------------------------------------------------------------+
|  PHASE A: Infrastructure & Prototype Verification (Modules 01 - 07)                                |
|  - Stand up OpenSearch 2.x container alongside PostgreSQL and Kafka.                               |
|  - Verify Java 21 OpenSearch client and health checks in hyrrapp-search-service.                   |
|                                                                                                    |
|  PHASE B: Event Pipeline & Dual-Writing (Modules 08 - 21)                                          |
|  - Deploy search outbox table in PostgreSQL and wire Kafka change events.                          |
|  - Execute historical bulk backfill to populate OpenSearch indexes.                               |
|  - Verify eventual consistency SLA (<= 2.0s) between DB and OpenSearch.                            |
|                                                                                                    |
|  PHASE C: Gateway Shadow Routing & Verification (Modules 22 - 34)                                  |
|  - Route internal search requests to hyrrapp-search-service in shadow mode.                        |
|  - Compare query results, relevance scores, and facet counts against monolith baseline.           |
|                                                                                                    |
|  PHASE D: Security Hardening & Caching Activation (Modules 35 - 47)                                |
|  - Enforce tenant isolation, talent PII masking invariants, and rate limiting.                     |
|  - Activate Redis query and facet caching with stampede mutex locks.                               |
|                                                                                                    |
|  PHASE E: Frontend Cutover & Monolith Deprecation (Modules 48 - 60)                                |
|  - Switch frontend search calls to unified HUSP client SDK.                                        |
|  - Enable gateway cutover flag (hyrrapp.gateway.cutoverSearch=true).                               |
|  - Deprecate monolithic SQL search specifications and decommission legacy endpoints.               |
+----------------------------------------------------------------------------------------------------+
```

