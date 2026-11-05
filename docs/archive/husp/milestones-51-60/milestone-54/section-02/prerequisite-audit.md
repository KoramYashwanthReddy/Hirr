# HUSP Module 54 — Prerequisite Audit & Architectural Inventory

## 1. Executive Summary & Audit Scope

Module 54 establishes the Capacity Planning and Horizontal Scaling strategy for the Hirr Unified Search Platform (HUSP). As search usage expands across candidate sourcing, job applications, employer profiles, and parsed recruitment artifacts, HUSP must scale predictably while preserving authoritative business data integrity, backend authorization, tenant isolation, and low-latency performance.

The non-negotiable architectural foundation of HUSP scaling is:
**PostgreSQL is the authoritative primary store. OpenSearch is a derived, disposable search representation. Redis is an ephemeral caching tier. Apache Kafka provides asynchronous event transport.**

Horizontal scaling decisions must be rooted in actual repository evidence, measured bottlenecks, and mathematical resource limits—not hypothetical cloud architectures or speculative autoscaling scripts.

---

## 2. Technology Baseline & Environment Inventory

- **Repository Root**: `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Active Git Branch**: `main`
- **Current Commit**: `5bcd6c95` (Applications completed and included in the subscription model)
- **Java Runtime**: Java 21.0.12 LTS (OpenJDK 64-Bit Server VM, Oracle Corporation)
- **Build Tool**: Apache Maven 3.9.16
- **Framework Baseline**: Spring Boot 3.3.5 / Spring Security 6 / Spring Data JPA & Redis
- **Search Engine**: OpenSearch 2.11+
- **Cache**: Redis 7.x (Dual-tier Guava L1 + Redis L2)
- **Message Transport**: Apache Kafka 3.x
- **Frontend**: Vanilla ES6 JavaScript modules

---

## 3. Review of Upstream Modules (Modules 1–53)

- **Module 3 & 4 (Search Infrastructure & Environment Configuration)**:
  Established containerized services (`docker-compose.microservices.yml`) and environment variable configuration (`SEARCH_SERVICE_PORT: 8088`, `OPENSEARCH_HOSTS`, `SPRING_KAFKA_BOOTSTRAP_SERVERS`).
- **Module 15 & 16 (Search Ingestion Workers & Idempotent Indexing)**:
  Single consumer concurrency per pod (`concurrency: 1`), batch size of 50 records (`max-poll-records: 50`), manual offset commit after OpenSearch indexing, deduplication via `SearchInboxEvent`.
- **Module 18, 20 & 22 (Unified Search, Retrieval & Pagination)**:
  Deep-pagination window clamped to `MAX_RESULT_WINDOW = 10,000`, max page size of 50 (default 20), query length capped at 200 characters.
- **Module 37 & 42 (Search Authorization & Tenant Isolation)**:
  Server-side tenant isolation enforced via `SearchPrincipal.companyId`. Client-supplied tenant IDs cannot override server context.
- **Module 43 (Dual-Tier Caching & Invalidation)**:
  Near-cache (Guava) + distributed cache (Redis) with TTLs (300s query, 3600s facet). Double-checked locking mitigates cache stampedes.
- **Module 45 & 46 (Observability & Baseline Performance Testing)**:
  Centralized Micrometer metrics (`SearchOperationMetrics`), baseline concurrency evaluation under 20–50 parallel threads.
- **Module 48 (Search Failure Handling & Bulkhead Isolation)**:
  Configured `SearchBulkhead` (`max-concurrent-calls: 50`, `acquire-timeout-ms: 100`) and exponential backoff retry policies.
- **Module 50, 51 & 52 (Deployment, Index Migration & Disaster Recovery)**:
  Zero-downtime index migration, atomic alias cutover, consistency verification gates, and degraded business continuity fallback to `LocalProjectionSearchEngine`.
- **Module 53 (Search API and Event Contract Evolution)**:
  URI-based `v1` versioning, schema version validation (supporting versions 1 and 2), and forward-compatible deserialization (`FAIL_ON_UNKNOWN_PROPERTIES = false`).

---

## 4. Runtime Architecture Inventory

| Component | Current Configuration | Scaling Mechanism | Scaling Constraint / Bottleneck |
| :--- | :--- | :--- | :--- |
| **Search Application Pods** | Spring Boot stateless JVM | Horizontal (Load balanced) | Bounded by PostgreSQL connection pool (`max_connections`) |
| **Search Concurrency** | `SearchBulkhead` (50 permits) | Configurable / Per-instance | CPU thread saturation under concurrent heavy BM25/vector execution |
| **OpenSearch Cluster** | Multi-node cluster (3 master/data nodes) | Horizontal data nodes | Shard allocation (1 primary + 1 replica per index family) |
| **PostgreSQL Pool** | HikariCP (`maximum-pool-size: 10`) | Per-pod connection pool | Total DB connections = $N \times 10 \le \text{max\_connections}$ (100) |
| **Redis Cache** | Standalone / Redis Cluster | Distributed key-value store | Memory working set size; network bandwidth on bulk invalidations |
| **Kafka Consumers** | 1 consumer per pod (`group-id`) | Horizontal across partitions | Max horizontal consumers bounded by topic partition count (3 partitions) |
| **Graceful Shutdown** | `timeout-per-shutdown-phase: 30s` | Spring Boot graceful lifecycle | Prevents mid-request dropping or uncommitted Kafka offsets |

