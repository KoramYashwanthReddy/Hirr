# Hirr Unified Search Platform (HUSP) — Module 02: Risk & Assumption Register

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_RISK_AND_ASSUMPTION_REGISTER.md`

---

## 2. Verified Facts vs. Unverified Assumptions

To ensure complete intellectual honesty and enterprise rigor, all architectural inputs are strictly segregated into verified facts and unverified assumptions:

### 2.1 Verified Facts (Empirically Confirmed via Codebase Audit)
1. **Language & Build**: Java 21 LTS is enforced in `pom.xml` (`<java.version>21</java.version>`). Both the core monolith and the microservices reactor compile cleanly.
2. **Framework Baseline**: Spring Boot 4.1.1 parent is configured across both root and microservice POMs.
3. **Database Architecture**: Master schema `schema.sql` (513 KB, 9,617 lines) defines 410 JPA entity tables in PostgreSQL.
4. **Existing Search Service**: `services/hyrrapp-search-service` exists on Port 8088, compiles with zero errors, and passes all 15 unit and integration tests.
5. **Existing Frontend Baseline**: Frontend is 100% pure HTML5, CSS3, and Vanilla JavaScript. Zero third-party frontend frameworks exist.
6. **Kafka Broker Configuration**: Apache Kafka 7.6.0 (KRaft mode) is configured on port 9094 in `docker-compose.microservices.yml`.
7. **OpenSearch Absence**: OpenSearch is currently absent from all Maven dependencies and Docker Compose files.

### 2.2 Unverified Assumptions (Requiring Validation in Future Modules)
1. **Cluster Sizing & Latency**: Assumed that a 3-node OpenSearch cluster with 4 vCPU and 8 GB RAM per node will sustain 500 queries/second at p95 <= 60ms. *(Must be empirically validated in Module 45)*.
2. **Kafka Backlog Throughput**: Assumed that the search event consumer can ingest 10,000 backfill events/minute without stalling consumer heartbeats. *(Must be validated in Module 14)*.
3. **Internal Network Latency**: Assumed that Gateway-to-Search-Service internal HTTP hop adds <= 3ms overhead in production Kubernetes pods. *(Must be validated in Module 22)*.
4. **Redis Cache Hit Ratio**: Assumed that 60% of job search queries will hit the Redis cache under production traffic distributions. *(Must be validated in Module 42)*.

---

## 3. Prioritized Architectural Risk Register

| Risk ID | Category | Description | Probability | Impact | Severity | Mitigation Strategy | Canonical Module Owner |
|---|---|---|---|---|---|---|---|
| **RISK-01** | Privacy / Regulatory | Candidate PII exposure via search index or response DTO | Low | **Critical** | **HIGH** | Strict projection-level exclusion: sensitive contact fields are physically omitted from `CandidateSearchDocument` schema. | **Module 17 & Module 37** |
| **RISK-02** | Infrastructure | OpenSearch cluster memory exhaustion (JVM Heap OOM) | Medium | High | **HIGH** | Cap page size to 100; enforce `max_result_window = 10000`; tune OpenSearch heap to 50% system RAM. | **Module 21 & Module 46** |
| **RISK-03** | Data Consistency | Event loss between PostgreSQL commit and OpenSearch indexing | Medium | High | **HIGH** | Enforce Transactional Outbox pattern; events written atomically in same DB transaction as business entity. | **Module 10 & Module 11** |
| **RISK-04** | Security | Cross-tenant data leakage on private application pipeline search | Low | **Critical** | **HIGH** | Server-side mandatory tenant filter injection derived strictly from cryptographically validated JWT claims. | **Module 36** |
| **RISK-05** | Performance | Query syntax ReDoS or expensive wildcard query denial of service | Medium | Medium | **MEDIUM** | Sanitize all search query strings; strip leading wildcards; cap boolean clauses at 1024. | **Module 28** |
| **RISK-06** | Performance | Cache stampede spike on OpenSearch cluster when popular cache expires | High | Medium | **MEDIUM** | Implement distributed mutex locking (`SETNX` with 5s expiry) so only one thread queries OpenSearch on cache miss. | **Module 43** |
| **RISK-07** | Performance | Talent scraping by automated recruiter accounts | Medium | Medium | **MEDIUM** | Enforce strict 20 RPM rate limit at Gateway specifically for candidate talent search endpoints. | **Module 44** |
| **RISK-08** | Accessibility | Autocomplete dropdown inaccessible to screen-reader users | High | Low | **MEDIUM** | Implement full WAI-ARIA combobox standards (`role="combobox"`, `aria-expanded`, `aria-activedescendant`). | **Module 50 & Module 53** |
| **RISK-09** | Reliability | Kafka consumer poison-pill event stalls search indexing pipeline | Low | High | **MEDIUM** | Dead-Letter Queue (DLQ) pattern: divert unparseable events to `search-dlq-events` after 3 retries. | **Module 13** |
| **RISK-10** | Operations | Long-running bulk reindex saturates primary PostgreSQL database | Medium | Low | **LOW** | Stream historical records in memory-bounded batches (1,000 records) with rate-limiting backpressure. | **Module 14** |

---

## 4. Technical Debt in Existing Search Code

1. **Relational Table Scans**: Monolith `JobSearchSpecification` executes `builder.like(builder.lower(...), "%" + term + "%")` against PostgreSQL `job_postings`.
2. **Expensive Facet Counting**: `JobSearchServiceImpl.getFilterSummary()` fires multiple sequential `COUNT(DISTINCT ...)` queries against primary relational tables.
3. **Sequential Domain Iteration**: `CandidateSearchServiceImpl` queries 4 separate repositories in series on every universal search request.
4. **Scattered Client Logic**: Query debouncing, history persistence, and URL parsing are implemented independently in `topbar.js`, `search.js`, and `jobs.js`.

*Resolution Plan*: Modules 03 through 54 systematically eliminate this technical debt by offloading search execution to OpenSearch, activating Redis caching, and consolidating frontend logic into `frontend/app/common/search/`.

