# Hirr Unified Search Platform (HUSP) — Module 02: Architecture Decision Records (ADRs)

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_ARCHITECTURE_DECISION_RECORDS.md`

---

## 2. Architecture Decision Records Index

* **ADR-02-001**: Autonomous Search Service (`hyrrapp-search-service`) vs. Monolithic Search Component
* **ADR-02-002**: Centralized Search Orchestration in `hyrrapp-search-service`
* **ADR-02-003**: OpenSearch 2.x as Non-Authoritative Derived Index Store
* **ADR-02-004**: PostgreSQL 16 as Sole Authoritative System of Record
* **ADR-02-005**: Event-Driven Change Data Capture via Apache Kafka KRaft
* **ADR-02-006**: Transactional Outbox Pattern for Atomic Entity Change Publication
* **ADR-02-007**: Multi-Layer Redis Caching with Deterministic Tenant Key Isolation
* **ADR-02-008**: Server-Side Tenant Context Derivation from Cryptographic JWT Claims
* **ADR-02-009**: Pure Vanilla JavaScript & HTML5 Frontend Search Client Architecture
* **ADR-02-010**: Backward-Compatible REST Contracts and Schema Evolution Strategy
* **ADR-02-011**: W3C Distributed Trace Context & PII-Redacted Logging
* **ADR-02-012**: In-Memory / Relational Local Projection Fallback for Developer Ergonomics

---

### ADR-02-001: Autonomous Search Service vs. Monolithic Component
* **Status**: **ACCEPTED**
* **Context**: HirrApp currently runs searches through `com.hyrrapp.modules.search` inside the monolith on Port 8080. Concurrently, `services/hyrrapp-search-service` exists on Port 8088 in the microservices reactor. We must decide the permanent deployment topology for HUSP.
* **Decision**: Establish **`hyrrapp-search-service`** as the dedicated, independently deployable search microservice behind `hyrrapp-gateway`.
* **Alternatives Considered**:
  - *Keep in Core Monolith*: Simpler deployment, but high search query volumes or expensive facet aggregations threaten the stability of transactional recruitment workflows.
  - *Separate Search Lambdas / Serverless*: High cold start latency (>500ms), incompatible with existing Maven monorepo conventions.
* **Trade-offs**: Adds an internal network hop from Gateway to Search Service (~2ms), but grants total failure isolation and independent horizontal scaling.
* **Security Implications**: Search service is isolated within `hyrrapp-ms-net` and never exposed directly to public internet.
* **Operational Implications**: Deployed as an independent Docker container with isolated memory/heap bounds.
* **Migration Implications**: Monolithic search endpoints serve as transitional proxies until Module 48 cutover.
* **Consequences for Later Modules**: Modules 03–28 implement query engines directly in `services/hyrrapp-search-service`.

---

### ADR-02-002: Centralized Search Orchestration
* **Status**: **ACCEPTED**
* **Context**: Universal search requires querying multiple indexes (jobs, companies, candidates) and merging results, while domain search targets a single index.
* **Decision**: Implement `SearchOrchestrationService` inside `hyrrapp-search-service` as the single coordinator for all retrieval, caching, and facet assembly.
* **Alternatives Considered**:
  - *Client-Side Orchestration*: Browser fires 3 parallel requests for jobs, companies, and candidates. Triples network connections and leaks orchestration logic to client.
  - *Gateway-Level Orchestration*: Complex aggregation code placed inside Spring Cloud Gateway. Violates single responsibility principle for edge proxies.
* **Trade-offs**: Slightly larger service boundary in `hyrrapp-search-service`, but guarantees unified pagination, atomic scoring, and consistent error handling.
* **Consequences for Later Modules**: Module 22 and Module 23 build on this orchestration service.

---

### ADR-02-003: OpenSearch 2.x as Non-Authoritative Derived Index Store
* **Status**: **ACCEPTED**
* **Context**: PostgreSQL unindexed wildcard queries (`LIKE '%term%'`) cause table scans and poor relevance.
* **Decision**: Deploy **OpenSearch 2.x** strictly as a derived, read-only inverted index. OpenSearch owns zero business records; all documents are disposable read projections.
* **Alternatives Considered**:
  - *PostgreSQL Native Full-Text (`tsvector`)*: Fails to scale on multi-facet aggregations and complex boolean field boosting.
  - *Elasticsearch 8.x*: Licensing ambiguities; OpenSearch provides an Apache 2.0 open-source baseline.
* **Trade-offs**: Operational responsibility of managing an OpenSearch cluster.
* **Security Implications**: OpenSearch node port 9200 is bound strictly to `127.0.0.1` and internal network `hyrrapp-ms-net`.
* **Consequences for Later Modules**: Modules 03–21 configure and populate OpenSearch indexes.

---

### ADR-02-004: PostgreSQL 16 as Sole Authoritative System of Record
* **Status**: **ACCEPTED**
* **Context**: Search projections and transactional records must never diverge into split-brain states.
* **Decision**: PostgreSQL 16 remains the exclusive source of truth for all canonical entities (`job_postings`, `user_profiles`, `companies`, `job_applications`). Search has zero authority to mutate these records.
* **Alternatives Considered**: Dual-mastering across PostgreSQL and OpenSearch (Rejected due to inevitable consistency drift).
* **Consequences for Later Modules**: Any action initiated from search (e.g. applying to a job) revalidates state against PostgreSQL before execution.

---

### ADR-02-005: Event-Driven Change Data Capture via Apache Kafka KRaft
* **Status**: **ACCEPTED**
* **Context**: Changes in PostgreSQL must synchronize to OpenSearch near real-time (SLA <= 2.0s) without blocking user HTTP threads.
* **Decision**: Use **Apache Kafka 7.6 (KRaft mode)** as the asynchronous event backbone.
* **Alternatives Considered**:
  - *Synchronous HTTP Calls*: Coupling source services directly to search service creates cascading failures if search is slow.
  - *RabbitMQ*: Kafka provides persistent replayability, partitioned ordering, and higher event throughput.
* **Consequences for Later Modules**: Modules 08–14 build the Kafka consumer pipeline and deduplication inbox.

---

### ADR-02-006: Transactional Outbox Pattern for Atomic Entity Publication
* **Status**: **ACCEPTED**
* **Context**: Directly publishing to Kafka inside a Spring `@Transactional` method causes dual-write anomalies if the database commits but Kafka is unreachable.
* **Decision**: Implement the **Transactional Outbox Pattern**. Entity updates and outbox events write atomically to the same PostgreSQL transaction.
* **Alternatives Considered**: Two-Phase Commit / XA Transactions (High complexity, poor performance).
* **Consequences for Later Modules**: Module 10 provisions `search_outbox_events` table and outbox publisher daemon.

---

### ADR-02-007: Multi-Layer Redis Caching with Deterministic Tenant Key Isolation
* **Status**: **ACCEPTED**
* **Context**: Repeated identical queries and facet requests generate redundant cluster load.
* **Decision**: Implement Redis 7 caching with strict tenant key namespacing (`husp:cache:<tenant_id>:<query_hash>`) and stampede mutex locks.
* **Alternatives Considered**: In-memory JVM cache (Guava/Caffeine). Lacks sharing across multiple search service instances.
* **Security Implications**: Cross-tenant data leakage is prevented by incorporating `tenantId` into every cache key.
* **Consequences for Later Modules**: Modules 42 and 43 implement the Redis query cache.

---

### ADR-02-008: Server-Side Tenant Derivation from Cryptographic JWT Claims
* **Status**: **ACCEPTED**
* **Context**: Client requests could attempt to spoof tenant identity via HTTP headers (e.g. `X-Tenant-ID: 99`).
* **Decision**: Ingress Gateway strips all untrusted client tenant headers. Tenant context is derived strictly on the server by parsing cryptographically signed JWT claims.
* **Security Implications**: Absolute protection against tenant identity spoofing.
* **Consequences for Later Modules**: Modules 35–38 enforce server-side tenant injection into all private query clauses.

---

### ADR-02-009: Pure Vanilla JavaScript & HTML5 Frontend Search Architecture
* **Status**: **ACCEPTED**
* **Context**: Modern search UIs often use React or Vue. HirrApp strictly requires HTML5, CSS3, and Vanilla JavaScript.
* **Decision**: Build a modular Vanilla JavaScript Search Client SDK (`husp-search-client.js`) and WAI-ARIA combobox component in `frontend/app/common/search/`.
* **Alternatives Considered**: Introducing React or Web Components with shadow DOM (Violates canonical repository rules).
* **Consequences for Later Modules**: Modules 48–54 implement the Vanilla JS client SDK, topbar integration, and mobile drawer.

---

### ADR-02-010: Backward-Compatible REST Contracts & Schema Evolution Strategy
* **Status**: **ACCEPTED**
* **Context**: Search APIs and index mappings will evolve across the 60 roadmap modules.
* **Decision**: Enforce additive-only contract evolution. Breaking API changes require new version prefixes (`/api/v2/search`). Index migrations use atomic OpenSearch alias swaps (`husp_jobs_active`).
* **Consequences for Later Modules**: Module 20 and Module 22 implement alias swapping and contract versioning.

---

### ADR-02-011: W3C Distributed Trace Context & PII-Redacted Logging
* **Status**: **ACCEPTED**
* **Context**: Troubleshooting asynchronous event pipelines requires distributed tracing, while regulatory privacy forbids logging candidate PII.
* **Decision**: Propagate standard W3C `traceparent` headers through Gateway, Search Service, and Kafka. Strip Authorization headers and mask recognized candidate PII patterns from Logback outputs.
* **Consequences for Later Modules**: Module 55 configures distributed tracing.

---

### ADR-02-012: In-Memory / Relational Local Projection Fallback Engine
* **Status**: **ACCEPTED**
* **Context**: Requiring a running OpenSearch cluster for unit tests or local development slows developer velocity and breaks zero-dependency workflows.
* **Decision**: Retain and harden `LocalProjectionSearchEngine` within `hyrrapp-search-service` as an automatic fallback when OpenSearch is disabled or unreachable.
* **Consequences for Later Modules**: Module 04 hardens the local projection fallback engine.

