# Hirr Unified Search Platform (HUSP) — Module 01: Architecture Gap Register

## 1. Register Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_ARCHITECTURE_GAP_REGISTER.md`

---

## 2. Priority Classification Guidelines
* **CRITICAL**: Architectural, security, or data-integrity flaw that prevents enterprise search operation, risks sensitive data exposure, or causes system-wide database collapse.
* **HIGH**: Major performance bottleneck, missing fundamental infrastructure component, or unscalable data-access pattern that limits adoption under production load.
* **MEDIUM**: Suboptimal integration pattern, lack of caching, missing accessibility standard, or code duplication across modules.
* **LOW**: Minor cosmetic deficiency, developer ergonomics improvement, or non-blocking documentation discrepancy.

---

## 3. Prioritized Architecture Gap Register

| Gap ID | Category | Severity | Description | Repository Evidence | Impact | Recommended Action | Canonical Module | Acceptance Condition |
|---|---|---|---|---|---|---|---|---|
| **GAP-HUSP-001** | Infrastructure | **CRITICAL** | Absence of OpenSearch cluster configuration and client SDK | Neither `pom.xml` contains OpenSearch dependencies; no OpenSearch container in `docker-compose.yml` or `docker-compose.microservices.yml`. | System cannot perform distributed full-text indexing, fuzzy matching, or token-based scoring. | Provision OpenSearch 2.x cluster and add `opensearch-java` client SDK. | **Module 02 & Module 03** | OpenSearch cluster operational on port 9200; client connects and verifies health. |
| **GAP-HUSP-002** | Security & Privacy | **CRITICAL** | Candidate PII exposure risk in direct entity search | Monolith `CandidateSearchServiceImpl` queries `UserProfile` and `User` directly, containing phone numbers, emails, and address fields. | Potential regulatory breach (GDPR/DPDP) if sensitive contact info or private candidate notes leak to unauthorized users. | Enforce strict projection-level isolation where PII fields are completely excluded from candidate search documents. | **Module 37** | Candidate search responses contain zero contact info, resume paths, or internal evaluation ratings. |
| **GAP-HUSP-003** | Performance & Scalability | **HIGH** | Relational SQL `LIKE` wildcard table scans on PostgreSQL | `JobSearchSpecification.java` uses `builder.like(builder.lower(...), "%" + term + "%")` across `job_postings`. | High CPU utilization, sequential table scans, and severe query degradation as dataset scales past 100k rows. | Offload all full-text search queries from PostgreSQL to OpenSearch distributed inverted indexes. | **Module 22** | Queries execute against OpenSearch in < 50ms with 0 queries dispatched to PostgreSQL OLTP for search. |
| **GAP-HUSP-004** | Performance & Scalability | **HIGH** | Expensive real-time facet counting against OLTP database | `JobSearchServiceImpl.getFilterSummary()` executes multiple parallel `COUNT(DISTINCT ...)` queries against primary tables. | Database connection pool exhaustion during peak search traffic. | Implement OpenSearch faceted aggregations (`terms` and `range` aggs) returning counts in single query roundtrip. | **Module 25** | Facet counts computed directly from search index; zero relational aggregation queries. |
| **GAP-HUSP-005** | Event Ingestion | **HIGH** | Missing Kafka event consumer in search service | `services/hyrrapp-search-service/pom.xml` has no `spring-kafka` dependency or `@KafkaListener` classes. | Search service cannot consume real-time domain events (`JobPostingPublishedEvent`, etc.) from Kafka broker. | Add Kafka consumer dependencies, configure consumer group `hyrrapp-search-group`, and bind topic listeners. | **Module 08 & Module 09** | Kafka consumers process published domain events and update search indexes with < 2.0s latency. |
| **GAP-HUSP-006** | Data Consistency | **HIGH** | Absence of Transactional Outbox for search synchronization | Monolithic entity update operations do not record change events in an outbox table dedicated to search propagation. | Risk of silent data inconsistency: database commits succeed, but network drops prevent search index updates. | Implement Transactional Outbox pattern and Debezium CDC / polling publisher for all searchable entities. | **Module 10 & Module 11** | All entity mutations write atomically to an outbox table; publisher guarantees at-least-once delivery. |
| **GAP-HUSP-007** | Performance | **MEDIUM** | Search query and facet results are not cached in Redis | Monolith configuration sets `spring.cache.type: none`; standalone service lacks Redis caching annotations. | Duplicate queries for identical search terms repeatedly hit the search engine or database. | Implement multi-tiered Redis caching for high-frequency queries and facet summaries with 60s - 300s TTL. | **Module 42 & Module 43** | Cache hit ratio > 60% for top 100 queries; p95 latency < 10ms on cached requests. |
| **GAP-HUSP-008** | Relevance | **MEDIUM** | Lack of BM25 token relevance, field boosting, and fuzzy matching | Monolith relies on crude SQL equality/substring; typo in search term returns 0 results. | Poor candidate and recruiter discovery experience; relevant jobs and talent are missed due to minor misspellings. | Configure OpenSearch analyzers with edge n-grams, BM25 scoring, and field boosting (`title^4`, `skills^3`). | **Module 23 & Module 24** | Searching for "Java Dev" ranks Java Developer above jobs with "Java" only in description; typos matched. |
| **GAP-HUSP-009** | Frontend Architecture | **MEDIUM** | Fragmented search implementations across frontend pages | Search logic is duplicated across `topbar.js`, `search.js`, and `jobs.js` without a shared client library. | Inconsistent debouncing, duplicate event listeners, and disparate query parameter naming. | Create unified `husp-search-client.js` and shared autocomplete controller in `frontend/app/common/search/`. | **Module 48 & Module 49** | All search inputs across the application utilize the standardized HUSP frontend module. |
| **GAP-HUSP-010** | Accessibility | **MEDIUM** | Autocomplete dropdowns lack WAI-ARIA combobox standard | `frontend/app/user/layout/topbar/topbar.js` lacks `role="combobox"`, `aria-expanded`, and `aria-activedescendant`. | Fails accessibility auditing (WCAG 2.1 AA); visually impaired users cannot navigate autocomplete via screen reader. | Add full ARIA attributes, keyboard arrow navigation, and `aria-live` announcement region. | **Module 53** | Lighthouse accessibility score of 100 on search views; passes screen reader audit. |
| **GAP-HUSP-011** | Security | **MEDIUM** | Absence of specialized rate limiting on candidate talent search | Global rate limit is 100 RPM, but no specific protection guards talent endpoints (`/api/v1/search/candidates`). | Potential for unauthorized talent harvesting or candidate scraping by automated recruiter accounts. | Implement strict token-bucket rate limiting (20 req/min, burst 30) specifically on candidate talent search. | **Module 35** | Exceeding 20 talent search requests/minute returns HTTP 429 with `Retry-After` header. |
| **GAP-HUSP-012** | Observability | **LOW** | Lack of search-specific telemetry, metrics, and latency SLOs | Micrometer is configured, but no custom timers measure query parsing, engine roundtrip, or indexing lag. | SREs cannot detect indexing backlogs or slow query degradation before users report issues. | Implement Micrometer meters: `search.query.latency`, `search.indexing.duration`, `search.index.lag.seconds`. | **Module 55 & Module 56** | Custom search metrics exposed on `/actuator/prometheus` with dashboard in Grafana. |

---

## 4. Gap Remediation Roadmap Alignment

The identified gaps map directly to the 9 phases of the HUSP roadmap:

* **Phase 1 (Infrastructure & Engine Core)**: Remediates `GAP-HUSP-001`.
* **Phase 2 (CDC, Outbox & Event Ingestion)**: Remediates `GAP-HUSP-005` and `GAP-HUSP-006`.
* **Phase 3 & Phase 4 (Projections, Query Engine & Relevance)**: Remediates `GAP-HUSP-003`, `GAP-HUSP-004`, and `GAP-HUSP-008`.
* **Phase 6 (Multi-Tenant Security & Privacy)**: Remediates `GAP-HUSP-002` and `GAP-HUSP-011`.
* **Phase 7 (Caching & Performance)**: Remediates `GAP-HUSP-007`.
* **Phase 8 (Frontend & Accessibility)**: Remediates `GAP-HUSP-009` and `GAP-HUSP-010`.
* **Phase 9 (Observability & Production Readiness)**: Remediates `GAP-HUSP-012`.

