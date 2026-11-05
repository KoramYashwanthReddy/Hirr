# Hirr Unified Search Platform (HUSP) — Module 01: Architecture Decision Register

## 1. Register Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_ARCHITECTURE_DECISION_REGISTER.md`

---

## 2. Architecture Decision Records (ADRs)

### ADR-001: Primary Search Engine Selection
* **Status**: Recommended / Baseline Established
* **Context**: HirrApp requires an enterprise-grade search engine capable of sub-50ms search latency, distributed full-text indexing, multi-field boosting, typo tolerance, and real-time faceted aggregations across millions of jobs, candidates, and companies. Currently, searches run directly against PostgreSQL using unindexed wildcard `LIKE '%term%'` queries.
* **Options Considered**:
  1. *OpenSearch 2.x*: Modern, open-source, enterprise-grade search and analytics suite offering distributed sharding, native analyzers, aggregations, and high availability.
  2. *PostgreSQL Full-Text Search (`tsvector` / `tsquery`)*: Relies on native PostgreSQL text search. Keeps architecture simple, but severely limits relevance tuning, couples search CPU load to OLTP transactions, and struggles with complex multi-facet counting at scale.
  3. *Embedded Lucene / Solr*: Embedded directly into the JVM. Requires extensive manual index management, memory tuning, and lacks cluster elasticity.
* **Benefits of OpenSearch**: Decouples search load from primary transactional database; provides native BM25 relevance, faceted aggregations, typo tolerance, and distributed horizontal scalability.
* **Risks & Trade-offs**: Introduces an additional distributed cluster to operate, monitor, and backup.
* **Repository Evidence**: `services/hyrrapp-search-service` was originally stubbed with an Elasticsearch-compatible interface (`ElasticsearchSearchEngine.java`), confirming the platform's architectural intent toward an external distributed search engine.
* **Recommendation**: **Adopt OpenSearch 2.x** as the primary search engine for HUSP. Maintain an in-memory/relational local fallback engine for isolated local developer testing.
* **Explicit Approval Required**: **NO** (Canonically specified in prompt context).

---

### ADR-002: Search Platform Topology & Deployment Boundary
* **Status**: Recommended
* **Context**: Determine whether HUSP should be implemented as an embedded module within the monolithic backend (`com.hyrrapp.modules.search`) or as an autonomous microservice (`services/hyrrapp-search-service`).
* **Options Considered**:
  1. *Autonomous Microservice (`hyrrapp-search-service` on Port 8088)*: Independently deployable service within the microservices aggregator, isolated behind `hyrrapp-gateway`, scaling independently based on search read traffic.
  2. *Monolithic Embedded Module*: Retaining search inside `careertrack-backend` core monolith. Easiest short-term deployment, but search memory leaks or query spikes directly threaten the entire application's availability.
* **Benefits of Microservice Topology**: Complete fault isolation, independent scaling, zero coupling with monolithic JPA entity lifecycle, and clean alignment with HirrApp's microservices migration roadmap.
* **Risks & Trade-offs**: Network hop from Gateway to Search Service (~2ms latency penalty); requires independent Docker container deployment.
* **Repository Evidence**: `services/hyrrapp-search-service` already exists as an established, compiling, and testing microservice in `services/pom.xml`.
* **Recommendation**: **Standardize on `hyrrapp-search-service`** as the deployment target for HUSP, while preserving the monolith search endpoints as transitional proxies during cutover.
* **Explicit Approval Required**: **NO**.

---

### ADR-003: Asynchronous Event Ingestion & Change Data Capture
* **Status**: Recommended
* **Context**: Changes to jobs, companies, and candidate profiles in PostgreSQL must be synchronized with OpenSearch search indexes reliably without blocking user transactions or causing data divergence.
* **Options Considered**:
  1. *Transactional Outbox Pattern + Apache Kafka*: Entity mutations and domain events are written atomically to an outbox table in the same PostgreSQL transaction. A background publisher relays events to Kafka topics consumed by `hyrrapp-search-service`.
  2. *Synchronous Dual-Write (Application writes to DB and OpenSearch simultaneously)*: High risk of distributed inconsistency if the search write fails after database commit. Blocks HTTP responses.
  3. *Periodic Scheduled Polling*: Batch job queries updated records every 5 minutes. High latency, misses real-time job expirations and candidate privacy updates.
* **Benefits of Outbox + Kafka**: Guarantees at-least-once delivery; decouples OLTP response times from search indexing; provides replayability and resilience against search cluster downtime.
* **Risks & Trade-offs**: Requires outbox table schema migrations and an event publisher daemon.
* **Repository Evidence**: `schema.sql` and manual migrations already implement outbox patterns (`recruitment_transactional_outbox` in `V103_1`); `docker-compose.microservices.yml` already runs Apache Kafka (`cp-kafka:7.6.0`).
* **Recommendation**: **Implement Transactional Outbox + Apache Kafka** for reliable asynchronous search synchronization across Phases 2 and 3.
* **Explicit Approval Required**: **NO**.

---

### ADR-004: Index Organization & Multi-Tenancy Strategy
* **Status**: Recommended
* **Context**: Determine how search documents across multi-tenant employers, public jobs, and talent should be partitioned within OpenSearch.
* **Options Considered**:
  1. *Dedicated Domain Indexes with Filtered Routing*: Separate indexes for core domains (`husp_jobs_v1`, `husp_companies_v1`, `husp_candidates_v1`). Tenant isolation on private records (applications, internal jobs) is enforced via mandatory query filters (`term: { company_id: <authTenantId> }`).
  2. *Index-per-Tenant*: Dedicated OpenSearch index for each company. Causes severe cluster shard explosion and management overhead as company count grows into thousands.
* **Benefits of Domain Indexes with Filtered Routing**: Scalable shard count, optimal index resource utilization, support for global public discovery alongside secure tenant-isolated search.
* **Risks & Trade-offs**: Strict architectural responsibility to ensure tenant filters are never omitted on private searches.
* **Recommendation**: **Adopt Dedicated Domain Indexes with Filtered Tenant Routing**.
* **Explicit Approval Required**: **NO**.

---

### ADR-005: Query Engine Relevance & Scoring Architecture
* **Status**: Recommended
* **Context**: HirrApp requires intelligent relevance ranking that prioritizes exact title matches, skills overlap, recency of publication, and verified company status.
* **Options Considered**:
  1. *Compound BM25 with Function Score & Decay*: Base BM25 text score combined with exponential decay on `posted_at` (favoring fresh jobs) and field boosting (`title^4.0`, `skills^3.0`, `company_name^2.0`, `description^1.0`).
  2. *Vector Embeddings / Semantic k-NN Search*: AI-powered semantic matching. Computationally expensive; can be layered as a hybrid search feature later, but unnecessary for the primary keyword/facet engine baseline.
* **Benefits of Compound BM25**: Deterministic, low-latency (<15ms), interpretable score explanations, native to OpenSearch.
* **Recommendation**: **Standardize on Compound BM25 with Function Score & Recency Decay** for Phase 4.
* **Explicit Approval Required**: **NO**.

---

### ADR-006: Frontend Search Component Architecture
* **Status**: Recommended
* **Context**: Multiple frontend pages (`topbar.js`, `search.js`, `jobs.js`) implement redundant search listeners and API calls. HirrApp strictly requires HTML5, CSS3, and Vanilla JavaScript without modern frontend frameworks.
* **Options Considered**:
  1. *Unified Vanilla JS Search Client SDK*: Create modular, reusable Vanilla JS modules (`husp-search-client.js`, `husp-autocomplete.js`, `husp-facet-drawer.js`) placed in `frontend/app/common/search/`.
  2. *Introduce a Frontend Framework (React/Vue)*: Strictly prohibited by HirrApp frontend constraints.
  3. *Leave Frontend Dispersed*: Retaining disparate scripts results in inconsistent accessibility, fragmented query caching, and difficult maintenance.
* **Benefits of Unified Vanilla JS SDK**: Zero framework overhead, 100% compliance with HirrApp baseline, shared state handling, and single point of integration for search telemetry.
* **Recommendation**: **Create a unified, modular Vanilla JavaScript Search SDK** under `frontend/app/common/search/`.
* **Explicit Approval Required**: **NO**.

---

### ADR-007: Caching & Rate-Limiting Policy
* **Status**: Recommended
* **Context**: Frequent search queries (e.g. empty-query facet requests or popular keywords like "Java") create unnecessary search cluster load. Additionally, talent search requires scraping protection.
* **Options Considered**:
  1. *Multi-Layer Redis Caching + Gateway Rate Limiting*: Cache top query results and facet summaries in Redis with a 60–300s TTL. Enforce 20 RPM rate limit on talent search and 100 RPM on general search at the Gateway.
  2. *No Caching*: Every keystroke hits OpenSearch. Wasteful cluster resources.
* **Benefits**: 60%+ reduction in OpenSearch query volume; protects talent database from automated scraping.
* **Recommendation**: **Adopt Redis Query Caching and Gateway Rate Limiting** for Phase 7.
* **Explicit Approval Required**: **NO**.

---

### ADR-008: Candidate Data Privacy & Talent Masking Invariants
* **Status**: Recommended / Non-Negotiable Security Invariant
* **Context**: Sourced talent discovery introduces severe compliance risks (GDPR, DPDP, CCPA). Candidate profiles contain personal contact info, resumes, and confidential evaluations.
* **Decision**: **Strict Projection-Level Exclusion of Sensitive PII**.
* **Rule**: Candidate search projections (`CandidateSearchProjection` in OpenSearch) **MUST NOT** contain phone numbers, email addresses, physical addresses, resume file paths, or private evaluation notes. Talent search responses only provide public professional badges and an authorized profile ID.
* **Recommendation**: Enforce this invariant at the index ingestion layer so that sensitive data is physically impossible to leak from search cluster storage.
* **Explicit Approval Required**: **NO** (Mandatory regulatory compliance rule).

