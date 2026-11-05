# HUSP Module 54 — Application Horizontal Scaling Review

## 1. Application Layer Statelessness Evaluation

The search application service (`hyrrapp-search-service`) is architecturally designed to scale horizontally across multiple instances behind a load balancer (L4/L7 reverse proxy).

### Key Architectural Invariants:
1. **Zero HTTP Session State**:
   All search endpoints are stateless. Authentication relies entirely on stateless cryptographic JWT bearer tokens (`SearchPrincipal`). Any application pod can handle any incoming request without sticky sessions.
2. **Externalized Cache Coordination**:
   L2 caching is delegated to Redis. Cache invalidation events triggered by write actions broadcast invalidation signals via Redis Pub/Sub (`hyrrapp.search.cache.invalidation`), ensuring local L1 Guava caches across all pods are evicted synchronously.
3. **No Local File System State**:
   Index definitions and schemas are compiled as classpath resources (`classpath:candidates-index-v1.json`). Document state resides strictly in OpenSearch and PostgreSQL.
4. **Thread-Safe Local Primitives**:
   All local services (metrics collectors, bulkhead semaphores, contract compatibility registries) use thread-safe data structures (`AtomicInteger`, `ConcurrentHashMap`, `Semaphore`).

---

## 2. Multi-Instance Risks & Mitigation

| Potential Risk | Multi-Instance Behavior | Mitigation Implemented |
| :--- | :--- | :--- |
| **Duplicate Index Ingestion** | Kafka partition distribution | Standard Kafka consumer group (`group-id`). Partitions are assigned to exactly one pod. |
| **Conflicting Index Migrations** | Two admins trigger migration simultaneously | `SearchIndexMigrationPlanRepository` locks active migration per family; second plan rejected. |
| **Stale Local L1 Caches** | Pod A updates entity, Pod B serves stale cache | Invalidation Pub/Sub evicts L1 caches across all active pods. |
| **Database Pool Over-Subscription**| Scaling to 15 pods exceeds PostgreSQL 100 max connections | Enforce `maxRecommendedInstances = 10` ceiling in capacity service. |
| **Rate Limit / Bulkhead Bypass** | Client sends 50 requests to Pod A and 50 to Pod B | Global rate-limiting should be enforced at API gateway / reverse proxy level. |

---

## 3. Horizontal Scaling Readiness Verdict

**Verdict**: The `hyrrapp-search-service` application layer is **fully ready for horizontal scaling up to 10 instances** without requiring code modifications or distributed lock managers.
Scaling beyond 10 instances requires external database connection pooling (PgBouncer).

