# Hirr Unified Search Platform (HUSP) — Module 02: Component & Service Boundaries

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_COMPONENT_AND_SERVICE_BOUNDARIES.md`

---

## 2. Canonical Boundary Decomposition Overview

To maintain loose coupling, prevent architectural drift, and ensure high maintainability, HUSP decomposes search capabilities into ten distinct architectural boundaries:

```
+----------------------------------------------------------------------------------------------------+
|                                    10 CANONICAL HUSP BOUNDARIES                                    |
+----------------------------------------------------------------------------------------------------+
|  [A] Search API Boundary                | Ingress validation, protocol translation, serialization  |
|  [B] Search Orchestration Boundary      | Multi-domain query routing, fan-out, response assembly   |
|  [C] Search Index Management Boundary   | Index mappings, analyzers, aliases, ILM lifecycle        |
|  [D] Data Ingestion & Sync Boundary     | CDC, Outbox, Kafka consumers, idempotency, backfill      |
|  [E] Retrieval & Query Engine Boundary  | OpenSearch query DSL generation, token filters, search   |
|  [F] Ranking & Relevance Boundary       | BM25 score tuning, field boosting, recency decay         |
|  [G] Auth & Tenant Isolation Boundary   | Principal verification, tenant filters, PII masking      |
|  [H] Cache Boundary                     | Redis key hashing, TTL enforcement, stampede mutex locks |
|  [I] Frontend Integration Boundary      | Vanilla JS client SDK, debouncing, accessibility (ARIA)  |
|  [J] Observability Boundary             | W3C trace context, custom Micrometer meters, alert rules |
+----------------------------------------------------------------------------------------------------+
```

---

## 3. Detailed Boundary Specifications

### A. Search API Boundary
* **Primary Responsibility**: Serves as the public and internal REST contract gateway. Validates query parameters, validates string lengths, bounds pagination (`size <= 100`), translates HTTP status codes, and returns uniform `ApiResponse<T>` envelopes.
* **Owned Classes / Components**: `com.hyrrapp.search.controller.GlobalSearchController`, `InternalSearchController`.
* **Inputs & Outputs**: Receives HTTP GET / POST requests with criteria; outputs standardized JSON responses.
* **Forbidden Couplings**: Must **never** import JPA entities from authoritative domain modules (`JobPosting`, `UserProfile`, `Company`); must **never** execute direct SQL transactions or mutate business records.
* **Failure Semantics**: Invalid parameters fail immediately with HTTP 400; unauthorized requests fail with HTTP 401/403.

### B. Search Orchestration Boundary
* **Primary Responsibility**: Coordinates multi-domain search execution. Determines whether a universal query requires fan-out across multiple indexes (Jobs, Companies, Candidates) or can be satisfied by a single domain index. Assembles composite search results and manages execution timeout budgets.
* **Owned Classes / Components**: `com.hyrrapp.search.service.SearchOrchestrationService`.
* **Inputs & Outputs**: Accepts validated `SearchQueryCommand`; coordinates with Retrieval and Cache boundaries; outputs composite `SearchResponsePayload`.
* **Forbidden Couplings**: Must not contain domain business logic (e.g. calculating job application eligibility or processing billing subscriptions).
* **Failure Semantics**: If one domain search times out during universal search, orchestration may return partial results with a warning flag (`partialResults: true`), provided security constraints are satisfied.

### C. Search Index Management Boundary
* **Primary Responsibility**: Manages physical OpenSearch index structures, index templates, schema mappings, token analyzers, edge n-gram filters, index aliases (`husp_jobs_active`), and Index State Management (ISM) rollover policies.
* **Owned Classes / Components**: `com.hyrrapp.search.index.IndexLifecycleManager`, `IndexSchemaRegistry`.
* **Inputs & Outputs**: Consumes schema migration JSON definitions; executes OpenSearch REST index management calls; outputs index health status.
* **Forbidden Couplings**: Must not depend on Hibernate auto-DDL; index mappings must be managed independently of JPA entity annotations.
* **Failure Semantics**: Index migration failures must halt startup in production environments to prevent schema drift.

### D. Data Ingestion & Synchronization Boundary
* **Primary Responsibility**: Ingests domain events from Apache Kafka (`search-domain-events`), deduplicates event deliveries via `search_inbox_events`, transforms domain payloads into search projection documents, and issues bulk index requests to OpenSearch.
* **Owned Classes / Components**: `com.hyrrapp.search.consumer.SearchEventConsumer`, `SearchIndexingServiceImpl`.
* **Inputs & Outputs**: Consumes Kafka `ConsumerRecord<String, DomainEvent>`; outputs OpenSearch `BulkRequest`.
* **Forbidden Couplings**: Must not call external third-party APIs during ingestion; must not perform synchronous blocking HTTP calls back to the source services.
* **Failure Semantics**: Deserialization or indexing errors must route poison-pill events to a Dead-Letter Queue (DLQ) after 3 retries, avoiding consumer group stalls.

### E. Retrieval & Query Processing Boundary
* **Primary Responsibility**: Translates search criteria into optimized OpenSearch query DSL. Constructs boolean queries (`must`, `filter`, `should`), applies location radius queries, and executes faceted aggregations.
* **Owned Classes / Components**: `com.hyrrapp.search.engine.OpenSearchQueryBuilder`, `SearchEngine`.
* **Inputs & Outputs**: Consumes `DomainSearchCriteria`; outputs raw OpenSearch `SearchResponse`.
* **Forbidden Couplings**: Must not bypass tenant or privacy filters; query generation must strictly enforce server-side security predicates.
* **Failure Semantics**: Unreachable OpenSearch cluster triggers circuit breaker and degrades gracefully to `LocalProjectionSearchEngine`.

### F. Ranking & Relevance Boundary
* **Primary Responsibility**: Applies scoring algorithms, field boosting weights (`title^4.0`, `skills^3.0`, `company^2.0`, `description^1.0`), recency decay functions (`decay: exp, scale: 30d`), and employer verification boosts.
* **Owned Classes / Components**: `com.hyrrapp.search.ranking.RelevanceScoringEngine`.
* **Inputs & Outputs**: Adjusts OpenSearch `function_score` query clauses before execution.
* **Forbidden Couplings**: Ranking logic must not include unvetted machine learning libraries or non-deterministic external network calls.
* **Failure Semantics**: If scoring scripts fail, query execution defaults to standard BM25 text match scoring.

### G. Authorization & Tenant-Isolation Boundary
* **Primary Responsibility**: Inspects authenticated `SecurityContext`, derives verified `tenantId` (company ID), injects mandatory tenant filters into private queries, restricts candidate talent search to authorized recruiter roles (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`), and guarantees projection-level PII exclusion.
* **Owned Classes / Components**: `com.hyrrapp.search.security.SearchSecurityEnforcer`, `TenantQueryFilterAspect`.
* **Inputs & Outputs**: Validates `Authentication` principal; injects non-removable `term` filters into queries.
* **Forbidden Couplings**: Must **never** delegate authorization decisions to frontend request parameters or trust client-supplied tenant headers.
* **Failure Semantics**: Any tenant context ambiguity or permission failure must **fail closed** immediately with HTTP 403.

### H. Cache Boundary
* **Primary Responsibility**: Manages transient Redis caching for high-frequency queries, autocomplete suggestions, and facet summaries. Enforces strict cache key namespacing (`husp:cache:<tenant_id>:<query_hash>`), TTL policies (60s–300s), and stampede protection.
* **Owned Classes / Components**: `com.hyrrapp.search.cache.SearchCacheManager`.
* **Inputs & Outputs**: Intercepts queries prior to OpenSearch execution; stores serialized JSON response payloads.
* **Forbidden Couplings**: Must not cache private unmasked candidate data; must not share cache keys across different tenants.
* **Failure Semantics**: Redis unavailability triggers **fail-open** behavior, routing requests directly to OpenSearch without throwing user errors.

### I. Frontend Integration Boundary
* **Primary Responsibility**: Provides a unified, modular Vanilla JavaScript Search Client SDK (`husp-search-client.js`) for the browser. Handles input debouncing (300ms), URL query synchronization, loading skeleton display, empty state rendering, and WCAG 2.1 AA accessibility (ARIA combobox).
* **Owned Files**: `frontend/app/common/search/husp-search-client.js`, `husp-autocomplete.js`, `husp-search.css`.
* **Inputs & Outputs**: Captures user input events; calls Gateway REST endpoints; renders DOM elements.
* **Forbidden Couplings**: Must not attempt direct connections to OpenSearch, Kafka, or Redis; must not execute client-side security filtering.
* **Failure Semantics**: Network disconnects render friendly user-facing toast alerts while retaining current filter selections.

### J. Observability Boundary
* **Primary Responsibility**: Captures and exposes operational telemetry across search query and ingestion paths. Records query latency timers, indexing throughput counters, consumer lag gauges, and cache hit ratios. Propagates W3C `traceparent` headers.
* **Owned Classes / Components**: `com.hyrrapp.search.observability.SearchTelemetryRegistry`.
* **Inputs & Outputs**: Emits Micrometer metrics to `/actuator/prometheus`; writes structured JSON logs to Logback.
* **Forbidden Couplings**: Must **never** log plaintext search queries containing candidate names, email addresses, passwords, or JWT tokens.
* **Failure Semantics**: Observability failures (e.g. Prometheus scrape timeout) must never impact search query execution.

