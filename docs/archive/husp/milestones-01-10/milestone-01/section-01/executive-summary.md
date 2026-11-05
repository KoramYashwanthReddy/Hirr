# Hirr Unified Search Platform (HUSP) — Module 01: Executive Summary

## 1. Document Control & Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Audience**: Principal Architects, Lead Engineers, Security Officers, QA Engineers
* **Canonical Path**: `docs/husp/module-01/MODULE_01_EXECUTIVE_SUMMARY.md`

---

## 2. Executive Overview & Purpose

HirrApp is an enterprise recruitment platform designed to connect talent, recruiters, hiring managers, company administrators, and interviewers. To fulfill its mission at enterprise scale, HirrApp requires an enterprise-grade, Google-inspired unified search platform—the **Hirr Unified Search Platform (HUSP)**. HUSP must deliver instant, relevant, faceted, secure, and multi-tenant search experiences across jobs, talent, companies, and recruitment records.

Module 01 represents the foundational audit, repository discovery, and architectural baseline for the officially finalized 60-module HUSP roadmap. This audit assesses the existing repository, inspects actual Java and Spring Boot backend components, evaluates PostgreSQL domain entities, analyzes security and authorization mechanisms, inspects Vanilla JavaScript and HTML frontend interfaces, examines infrastructure configurations, runs safe build and test verifications, documents architectural gaps, and establishes an implementation baseline for Modules 02 through 60 without premature code modification.

---

## 3. Repository Architecture & Topology Baseline

The repository at `careertrack-backend` exhibits a hybrid architectural state:

1. **Active Core Monolith (`src/main/java/com/hyrrapp`)**:
   - Built on **Java 21** and **Spring Boot 4.1.1** (using `org.springframework.boot:spring-boot-starter-parent:4.1.1`).
   - Packaged as a unified JAR (`com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT`).
   - Contains 30+ internal domain packages (`modules/auth`, `modules/jobs`, `modules/candidate`, `modules/company`, `modules/application`, `modules/interview`, `modules/search`, etc.).
   - Contains **410 JPA entity classes** mapped to PostgreSQL tables via `src/main/resources/schema.sql` (513 KB, 9,617 lines) and manual versioned migrations (`src/main/resources/db/manual/V100_1...` to `V134_1...`).
   - Embeds the frontend static assets directly: `frontend/` is copied into `target/classes/static` during Maven packaging.

2. **Microservices Aggregator Reactor (`services/pom.xml`)**:
   - Multi-module Maven reactor (`com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT`) encompassing 15 autonomous microservice submodules:
     - `hyrrapp-common`, `hyrrapp-gateway` (Port 8080), `hyrrapp-notification-service` (Port 8082), `hyrrapp-billing-service` (Port 8083), `hyrrapp-identity-service` (Port 8084), `hyrrapp-profile-service` (Port 8085), `hyrrapp-company-service` (Port 8086), `hyrrapp-interview-service` (Port 8087), `hyrrapp-social-service` (Port 8089), `hyrrapp-messaging-service` (Port 8090), `hyrrapp-recommendation-service` (Port 8091), `hyrrapp-search-service` (Port 8088), `hyrrapp-governance-service` (Port 8092), `hyrrapp-jobs-service` (Port 8093), and `hyrrapp-applications-service` (Port 8094).
   - Contains an initial standalone search prototype (`services/hyrrapp-search-service`) developed during Module 39 of the microservices transition track.

---

## 4. Current Search Implementation Status

The repository currently contains **two distinct search implementations**:

| Dimension | Monolithic Search Module (`com.hyrrapp.modules.search`) | Standalone Microservice Prototype (`services/hyrrapp-search-service`) |
|---|---|---|
| **Location** | `src/main/java/com/hyrrapp/modules/search` | `services/hyrrapp-search-service` |
| **Port / Ingress** | Port 8080 (embedded in monolithic Spring context) | Port 8088 (accessible via Gateway `/api/v1/search/**`) |
| **Controllers** | `JobSearchController`, `CandidateSearchController`, `GlobalSearchController`, `ApplicationSearchController`, `InterviewSearchController` | `GlobalSearchController` (`/api/v1/search/**`), `InternalSearchController` (`/internal/v1/search/**`) |
| **Underlying Engine** | PostgreSQL SQL queries via JPA `Specification` using `LIKE` / `ILIKE '%term%'` wildcard operators | Dual-engine abstraction: `LocalProjectionSearchEngine` (JPA/in-memory token matching) + `ElasticsearchSearchEngine` (toggle stubbed, disabled) |
| **Data Storage** | Primary transactional tables (`job_postings`, `user_profiles`, `companies`, `skills`, `user_search_histories`) | Dedicated read-model projection tables (`search_job_projections`, `search_company_projections`, `search_candidate_projections`, `search_recent_history`) |
| **Synchronization** | Synchronous relational queries against live OLTP database | Asynchronous domain events via `search_inbox_events` (`JobPostingPublishedEvent`, `JobPostingClosedEvent`, etc.) |
| **OpenSearch Status** | Completely absent | Absent (stubbed Elasticsearch toggle pointing to `localhost:9200`, disabled by default) |
| **Client UI Usage** | Actively targeted by `frontend/app/user/search/search.api.js` and `topbar.js` | Configured in Gateway routes, but not yet adopted as the canonical enterprise search engine |

---

## 5. Major Reusable Assets

The audit identified substantial, well-architected assets ready for immediate reuse in HUSP:

1. **JPA Criteria & Query Models**:
   - `JobSearchCriteria`, `ApplicationSearchCriteria`, `InterviewSearchCriteria` in `src/main/java/com/hyrrapp/modules/search/criteria/` provide thoroughly modeled search filter parameters (work mode, employment type, salary range, experience level, skill tags, dates).
2. **Search DTO Contracts**:
   - `CandidateSearchDtos`, `JobSearchResultDto`, `JobSearchFilterSummaryDto`, `JobSearchSuggestionDto`, `GlobalSearchResponse` offer established schemas for search results, suggestions, and facet summaries.
3. **Decoupled Projection Schema**:
   - `search_job_projections`, `search_company_projections`, and `search_candidate_projections` in `services/hyrrapp-search-service/src/main/resources/schema.sql` offer an established read-model structure that separates search queries from OLTP database contention.
4. **Event Inbox Deduplication**:
   - `SearchIndexingServiceImpl` in `hyrrapp-search-service` provides an idempotent event ingestion pattern via `search_inbox_events` preventing duplicate processing of asynchronous domain events.
5. **Modern Topbar & Search UI**:
   - `frontend/app/user/layout/topbar/topbar.js` and `topbar.css` feature a global search input (`#usr-global-search`) with `?K` keyboard shortcut, debounced input handling, recent search history drawer, and autocomplete dropdown container.
6. **Dedicated User Search Page**:
   - `frontend/app/user/search/search.html`, `search.css`, `search.js` provides a responsive multi-tab search interface with categories (`Jobs`, `People`, `Companies`, `Resume Templates`) and pagination controls.

---

## 6. Major Verified Gaps & Architectural Deficiencies

The technical audit confirmed several fundamental architectural gaps:

1. **No Production OpenSearch Infrastructure (CRITICAL)**:
   - Neither `pom.xml` contains OpenSearch dependencies (e.g., `org.opensearch.client:opensearch-java` or `spring-data-opensearch`).
   - OpenSearch is missing from `docker-compose.yml` and `docker-compose.microservices.yml`.
   - The standalone prototype only has an unverified, disabled Elasticsearch HTTP toggle.
2. **Relational Database Bottleneck (HIGH)**:
   - All monolithic search endpoints execute unindexed wildcard SQL `LIKE '%term%'` and multi-table joins across PostgreSQL. Under enterprise load, this causes table scans, query timeouts, and high CPU utilization.
3. **Missing Asynchronous Event Pipeline (HIGH)**:
   - While `confluentinc/cp-kafka:7.6.0` is declared in `docker-compose.microservices.yml`, `hyrrapp-search-service` does NOT declare Kafka consumer dependencies or listener annotations. Event ingestion is currently simulated via synchronous HTTP `/internal/v1/search/events`.
4. **No Change Data Capture (CDC) or Transactional Outbox for Search (HIGH)**:
   - Changes in the monolith's jobs, companies, and candidate profiles do not systematically populate an outbox table for search indexing, risking consistency drift between primary data and search projections.
5. **Data Privacy & PII Exposure Risk (CRITICAL)**:
   - The monolith's `CandidateSearchServiceImpl` queries `UserProfile` and `User` directly. While basic privacy flags exist (`is_searchable`), robust field-level masking (redacting phone numbers, email, physical addresses, private notes, and internal ratings) must be enforced at the projection layer before enterprise rollout.
6. **Fragmented Search Interfaces in Frontend (MEDIUM)**:
   - Search functionality is scattered across `frontend/app/user/search`, `frontend/app/user/jobs`, `frontend/app/user/layout/topbar`, and role-specific screens without a unified client search SDK or shared state management.

---

## 7. Critical Architecture Decisions Summary

Based on empirical repository analysis, the following architectural decisions are established:

* **ADR-001 (Search Engine Core)**: Standardize on **OpenSearch 2.x** for full-text search, distributed indexing, and faceted aggregations, eliminating direct SQL `LIKE` queries from the serving path.
* **ADR-002 (Topology)**: Position **`hyrrapp-search-service`** as the dedicated, autonomous search microservice behind `hyrrapp-gateway`, maintaining non-authoritative read-model projections.
* **ADR-003 (Event Ingestion)**: Implement a **Transactional Outbox + Apache Kafka** pipeline to guarantee reliable, at-least-once change propagation from PostgreSQL to OpenSearch.
* **ADR-004 (Dual-Engine Fallback)**: Maintain an in-memory / relational projection fallback mechanism within `hyrrapp-search-service` to ensure continuous local development without mandatory external container dependencies.
* **ADR-005 (Frontend Baseline)**: Maintain HirrApp's **Vanilla JavaScript, HTML5, and CSS3** standard without adding frontend frameworks, providing a unified search client script across all user roles.

---

## 8. Verification & Build Health

All audit findings were empirically verified against the live workspace:
* **Maven Test Compilation**: Executed `mvnw.cmd test-compile` on root project (`com.hyrrapp:hyrrapp`). Successfully compiled 700 test source files under Java 21 with **BUILD SUCCESS** (48.6s).
* **Monolith Unit Tests**: Executed `JobSearchServiceTest`. All 6 tests ran with **0 failures, 0 errors** (2.1s).
* **Search Microservice Tests**: Executed `mvnw.cmd test -f services/hyrrapp-search-service/pom.xml`. All 15 tests (2 architectural invariant tests, 5 query engine unit tests, 8 integration tests) passed with **0 failures, 0 errors** (21.2s).

---

## 9. Conclusion & Readiness for Module 02

Module 01 is complete. The repository structure, backend services, database models, frontend interfaces, security mechanisms, and infrastructure configurations have been thoroughly mapped and verified. No functional code from Modules 02 through 60 was implemented prematurely. The repository is ready to proceed to **Module 02: OpenSearch Cluster Design and Search Infrastructure Provisioning**.

