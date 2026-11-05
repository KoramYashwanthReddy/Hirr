# Hirr Unified Search Platform (HUSP) — Module 01: 60-Module Implementation Dependency Matrix

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_60_MODULE_DEPENDENCY_MATRIX.md`

---

## 2. Canonical Roadmap Architecture (9 Phases / 60 Modules)

The HirrApp Unified Enterprise Search Platform (HUSP) roadmap consists of exactly 60 finalized modules organized into 9 sequential architectural phases:

* **Phase 1: Architecture Discovery, Foundation & OpenSearch Infrastructure Baseline** (Modules 01–07)
* **Phase 2: Event-Driven Change Data Capture, Outbox & Data Ingestion Pipelines** (Modules 08–14)
* **Phase 3: Core Domain Search Projections & Index Lifecycle Management** (Modules 15–21)
* **Phase 4: Unified Query Engine, Multi-Match Relevance & Ranking Algorithms** (Modules 22–28)
* **Phase 5: Autocomplete, Typeahead, Spell Correction & Query Suggestion Engine** (Modules 29–34)
* **Phase 6: Multi-Tenant Security, RBAC, Privacy Guardrails & Tenant Isolation** (Modules 35–41)
* **Phase 7: Caching Strategy, Performance Optimization & High-Throughput Scaling** (Modules 42–47)
* **Phase 8: Unified Frontend Search Interfaces, Facets, Responsive Views & Accessibility** (Modules 48–54)
* **Phase 9: Observability, Search Analytics, Disaster Recovery & Production Readiness** (Modules 55–60)

---

## 3. Complete 60-Module Traceability & Dependency Matrix

| Mod # | Canonical Module Name | Phase | Required Existing Components | Upstream Hard Dependencies | Upstream Soft Dependencies | Current Repository Status | Readiness | Identified Blockers | Starting Condition |
|---|---|---|---|---|---|---|---|---|---|
| **01** | **Search Platform Repository Audit and Architecture Discovery** | Phase 1 | Entire repository, pom.xml, frontend, schema.sql | None | None | Completed & Verified | **GO** | None | Execution completed in Module 01. |
| **02** | **OpenSearch Cluster Design and Search Infrastructure Provisioning** | Phase 1 | `docker-compose.microservices.yml`, `deploy/k8s` | Module 01 | None | Missing OpenSearch container | **READY** | None | Approved cluster specification (2.x). |
| **03** | **OpenSearch Java Client Integration and Health Verification** | Phase 1 | `services/hyrrapp-search-service/pom.xml` | Module 02 | Module 01 | No client SDK in pom.xml | **PREREQ** | Blocked by Module 02 | Running OpenSearch instance. |
| **04** | **Local Projection and Resilient Fallback Search Engine** | Phase 1 | `LocalProjectionSearchEngine.java` | Module 01 | Module 03 | Implemented in prototype | **READY** | None | Standalone test suite operational. |
| **05** | **Base Search Configuration, Environments and Secrets Management** | Phase 1 | `application.yaml`, `application-prod.yaml` | Module 03 | Module 04 | Basic properties exist | **PREREQ** | Blocked by Module 03 | OpenSearch client properties standardized. |
| **06** | **Search Infrastructure Containerization and Local Developer Workflow** | Phase 1 | `docker-compose.yml`, Dockerfiles | Module 02, 05 | None | Docker configuration baseline | **PREREQ** | Blocked by Module 02 | Compose stack updated with OpenSearch. |
| **07** | **Search Platform CI/CD Gates and Automated Verification Baseline** | Phase 1 | `.github/workflows/microservices-ci.yml` | Module 03, 06 | Module 04 | CI workflows active | **PREREQ** | Blocked by Module 06 | Automated OpenSearch test execution. |
| **08** | **Kafka Event Broker Configuration and Search Topic Provisioning** | Phase 2 | `kafka-services` in compose, module-09 docs | Module 01, 02 | None | Kafka running on 9094; topics not bound | **READY** | None | Kafka cluster operational in Docker. |
| **09** | **Asynchronous Search Event Consumer and Deserialization Pipeline** | Phase 2 | `services/hyrrapp-search-service` | Module 08 | Module 03 | No Kafka listener in search service | **PREREQ** | Blocked by Module 08 | Search topic contracts formalized. |
| **10** | **Transactional Outbox Pattern and Entity Change Event Generation** | Phase 2 | `schema.sql`, `modules.jobs`, `modules.company` | Module 08 | Module 01 | Recruitment outbox exists; search outbox missing | **READY** | None | Outbox table migration drafted. |
| **11** | **Change Data Capture (CDC) Pipeline and Debezium Integration** | Phase 2 | PostgreSQL 16 WAL, Kafka Connect | Module 10 | Module 08 | Debezium not containerized | **PREREQ** | Blocked by Module 10 | PostgreSQL logical replication enabled. |
| **12** | **Search Inbox Deduplication, Ordering and Idempotent Ingestion** | Phase 2 | `search_inbox_events`, `SearchIndexingServiceImpl` | Module 09 | Module 10 | Implemented in search prototype | **PREREQ** | Blocked by Module 09 | Kafka message stream active. |
| **13** | **Dead-Letter Queue (DLQ) Management and Event Poison-Pill Quarantine** | Phase 2 | Error handling, Kafka topics | Module 12 | Module 09 | DLQ patterns defined in Module 36 | **PREREQ** | Blocked by Module 12 | Poison pill routing tests available. |
| **14** | **Historical Data Backfill and Zero-Downtime Bulk Reindexing** | Phase 2 | Authoritative JPA repositories, paging | Module 12 | Module 03 | `/internal/v1/search/reindex` stubbed | **PREREQ** | Blocked by Module 12 | Database paging streams verified. |
| **15** | **Index Schema Design, Mapping Templates and Analyzers** | Phase 3 | OpenSearch 2.x, keyword analyzers | Module 03 | Module 01 | No OpenSearch mapping JSONs | **PREREQ** | Blocked by Module 03 | OpenSearch analyzer specifications. |
| **16** | **Job Posting Search Projection and Lifecycle State Ingestion** | Phase 3 | `JobPosting.java`, `JobSearchProjection.java` | Module 15, 12 | Module 09 | Projection model exists in H2 | **PREREQ** | Blocked by Module 15 | Active job index mapping verified. |
| **17** | **Candidate Talent Search Projection and Privacy Masking Invariants** | Phase 3 | `UserProfile.java`, `CandidateSearchProjection` | Module 15, 12 | Module 09 | Projection model exists; privacy needs lock | **PREREQ** | Blocked by Module 15 | Strict PII exclusion invariants ratified. |
| **18** | **Company and Employer Search Projection and Verification Sync** | Phase 3 | `Company.java`, `CompanySearchProjection.java` | Module 15, 12 | Module 09 | Basic company projection exists | **PREREQ** | Blocked by Module 15 | Verification status event pipeline ready. |
| **19** | **Recruitment Document and Attachment Metadata Search Projection** | Phase 3 | `data/documents`, recruitment entities | Module 15, 12 | Module 09 | Metadata entities exist in schema | **PREREQ** | Blocked by Module 15 | Attachment metadata schema drafted. |
| **20** | **Index Aliases, Zero-Downtime Re-Aliasing and Versioning** | Phase 3 | OpenSearch aliases API | Module 15 | Module 14 | Index aliasing not implemented | **PREREQ** | Blocked by Module 15 | Atomic alias swap script verified. |
| **21** | **Index Lifecycle Management (ILM), Sharding and Retention Policies** | Phase 3 | OpenSearch ISM policies | Module 20 | Module 15 | ISM not configured | **PREREQ** | Blocked by Module 20 | Shard allocation rules defined. |
| **22** | **Unified Search REST API Contracts and Ingress Gateway Routing** | Phase 4 | `hyrrapp-gateway`, `GlobalSearchController` | Module 03, 16 | Module 01 | REST endpoints mapped in monolith | **PREREQ** | Blocked by Module 16 | Gateway reverse proxy configured. |
| **23** | **Multi-Match Full-Text Query Builder and Field Boosting Engine** | Phase 4 | OpenSearch QueryBuilders | Module 22 | Module 15 | Field boosting verified in local engine | **PREREQ** | Blocked by Module 22 | OpenSearch multi-match query builder. |
| **24** | **BM25 Relevance Tuning, Freshness Decay and Scoring Strategies** | Phase 4 | OpenSearch function score / script score | Module 23 | Module 16 | Scoring stubbed in local engine | **PREREQ** | Blocked by Module 23 | Relevance evaluation dataset created. |
| **25** | **Multi-Faceted Filtering and Aggregation Buckets Engine** | Phase 4 | `JobSearchFilterSummaryDto.java` | Module 23 | Module 16 | SQL facet counts in monolith | **PREREQ** | Blocked by Module 23 | OpenSearch terms/range aggs implemented. |
| **26** | **Geo-Distance, Location Radius and Remote Work Query Capabilities** | Phase 4 | Location fields, geo_point mapping | Module 23 | Module 15 | Text location matching only | **PREREQ** | Blocked by Module 23 | Geo coordinates geocoding strategy. |
| **27** | **Structured Pagination, Deep Paging Safeguards and Search After** | Phase 4 | Spring Data Pageable, `search_after` | Module 22 | Module 23 | Standard offset paging in monolith | **PREREQ** | Blocked by Module 22 | Deep paging clamp (`size <= 100`). |
| **28** | **Complex Boolean Query Parsing, Term Sanitization and Syntax Fencing** | Phase 4 | Lucene query parser, regex sanitization | Module 23 | Module 22 | Simple criteria parser in monolith | **PREREQ** | Blocked by Module 23 | Boolean AST parser and fuzz tester. |
| **29** | **Autocomplete and Typeahead Search Dictionary Architecture** | Phase 5 | `JobSearchSuggestionDto.java` | Module 22 | Module 15 | Suggestion endpoint in monolith | **PREREQ** | Blocked by Module 22 | Suggestion dictionary model defined. |
| **30** | **Edge N-Gram and Completion Suggester Index Implementation** | Phase 5 | OpenSearch completion suggester | Module 29 | Module 15 | In-memory prefix matching in prototype | **PREREQ** | Blocked by Module 29 | Suggester index deployed and tested. |
| **31** | **Contextual Category Suggestions across Jobs, Skills and Companies** | Phase 5 | Categories DTO, suggestions controller | Module 30 | Module 16, 18 | Multi-category suggestions in monolith | **PREREQ** | Blocked by Module 30 | Categorized suggestion ranking rules. |
| **32** | **Fuzzy Matching, Typo Tolerance and Levenshtein Distance Tuning** | Phase 5 | OpenSearch fuzziness parameter | Module 30 | Module 24 | Levenshtein tuning in local prototype | **PREREQ** | Blocked by Module 30 | Typo tolerance benchmark dataset. |
| **33** | **"Did You Mean?" Spell Correction and Query Alternative Generation** | Phase 5 | Phrase suggester, candidate generator | Module 32 | Module 29 | Not implemented | **PREREQ** | Blocked by Module 32 | Spell correction phrase dictionary. |
| **34** | **User Search History Persistence, Recent Queries and Query Clearing** | Phase 5 | `user_search_histories`, repository | Module 22 | Module 01 | Monolith entity and CRUD active | **PREREQ** | Blocked by Module 22 | History API wired to authenticated user. |
| **35** | **Search Platform Security Configuration and JWT Identity Propagation** | Phase 6 | `SecurityConfig.java`, `JwtAuthenticationFilter` | Module 22 | Module 01 | JWT validation verified across stack | **READY** | None | Security filter chain wired to search. |
| **36** | **Multi-Tenant Isolation and Cryptographic Tenant Boundary Enforcement** | Phase 6 | `TenantContextFilter.java` | Module 35 | Module 22 | Tenant context filter active in monolith | **PREREQ** | Blocked by Module 35 | Filtered tenant query rules ratified. |
| **37** | **Candidate Data Protection, PII Redaction and Sovereign Talent Masking** | Phase 6 | `CandidateSearchProjection.java` | Module 36 | Module 17 | Masking rules verified in local engine | **PREREQ** | Blocked by Module 36 | Strict projection schema verification. |
| **38** | **Role-Based Access Control (RBAC) and Role-Specific Search Filtering** | Phase 6 | `Role.java` (`RECRUITER`, `USER`, etc.) | Module 35 | Module 22 | RBAC verified in search integration test | **PREREQ** | Blocked by Module 35 | Role authority matrix tests passing. |
| **39** | **Recruiter Subscription Quota and Entitlement Search Gating** | Phase 6 | `RecruitmentEntitlementEvaluationService` | Module 38 | Module 35 | Entitlement models active in billing | **PREREQ** | Blocked by Module 38 | Quota reservation integration verified. |
| **40** | **GDPR Right-to-be-Forgotten and Immediate Erasure Propagation** | Phase 6 | `V106_1`, deletion event listeners | Module 37 | Module 12 | GDPR erasure scripts in monolith | **PREREQ** | Blocked by Module 37 | Purge event propagation latency <= 2s. |
| **41** | **Security Penetration Testing, Cross-Tenant Fencing and Audit Logging** | Phase 6 | OWASP Top 10 suites, audit logger | Module 36, 37 | Module 38 | Security test baseline in monolith | **PREREQ** | Blocked by Module 36 | Zero cross-tenant leakage confirmed. |
| **42** | **Redis Search Query Caching Architecture and Multi-Tier Invalidation** | Phase 7 | Redis 7 Alpine, Spring Data Redis | Module 22 | Module 01 | Redis container active on 6379/6380 | **READY** | None | Cache key taxonomy defined. |
| **43** | **Facet and Aggregation Result Caching and Stampede Protection** | Phase 7 | Redis Lettuce pool, mutex locking | Module 42 | Module 25 | Facet calculation active in monolith | **PREREQ** | Blocked by Module 42 | Mutex lock decorator on facet cache. |
| **44** | **Gateway Token-Bucket Rate Limiting and Search Abuse Protection** | Phase 7 | `RateLimitingFilter.java`, Gateway | Module 22 | Module 35 | Rate limiter active in monolith | **PREREQ** | Blocked by Module 22 | Rate limit tiering (20 RPM talent). |
| **45** | **High-Concurrency Load Testing and Latency Profiling Suite** | Phase 7 | JMeter / Gatling scripts | Module 43 | Module 42 | Smoke-test scripts exist in repo | **PREREQ** | Blocked by Module 43 | 500 RPS benchmark environment ready. |
| **46** | **JVM Memory Optimization, OpenSearch Heap Tuning and Connection Pooling** | Phase 7 | HikariCP, JVM GC flags, OpenSearch JVM | Module 45 | Module 02 | Hikari pool tuned to 20 conns | **PREREQ** | Blocked by Module 45 | Heap allocation profiles analyzed. |
| **47** | **Read-After-Write Consistency Verification and Synchronization SLA** | Phase 7 | SLA verification tests | Module 42 | Module 12 | Synchronization SLA targets established | **PREREQ** | Blocked by Module 42 | End-to-end sync verification suite. |
| **48** | **Unified Vanilla JavaScript Search Client SDK and HTTP Transport** | Phase 8 | `search.api.js`, `fetch` patterns | Module 22 | Module 01 | Native fetch client in user search | **PREREQ** | Blocked by Module 22 | Unified client module in common/search. |
| **49** | **Global Topbar Search Integration, Shortcut Binding and Quick Results** | Phase 8 | `topbar.html`, `topbar.js`, `topbar.css` | Module 48 | Module 31 | Topbar search active in candidate UI | **PREREQ** | Blocked by Module 48 | Topbar bound to HUSP client SDK. |
| **50** | **Interactive Autocomplete and Typeahead Dropdown Component** | Phase 8 | `#usr-search-autocomplete-dropdown` | Module 48, 49 | Module 30 | Dropdown injection in topbar.js | **PREREQ** | Blocked by Module 48 | Keyboard navigation & highlight active. |
| **51** | **Universal Multi-Category Search Results Page and Tabbed Navigation** | Phase 8 | `search.html`, `search.js`, `search.css` | Module 48 | Module 22 | Universal search page fully styled | **PREREQ** | Blocked by Module 48 | Search results stream bound to HUSP API. |
| **52** | **Dynamic Faceted Filter Drawer, Sliders and Multi-Select Badges** | Phase 8 | `jobs.html`, `jobs.js`, CSS facet chips | Module 51 | Module 25 | Facet sidebar styled in jobs.html | **PREREQ** | Blocked by Module 51 | Facet drawer updates URL params. |
| **53** | **WCAG 2.1 AA Accessibility, ARIA Combobox and Screen-Reader Support** | Phase 8 | Semantic HTML, ARIA attributes | Module 50, 51 | Module 49 | Semantic HTML baseline present | **PREREQ** | Blocked by Module 50 | Lighthouse a11y score 100 verified. |
| **54** | **Responsive Mobile Search Layout, Touch Gestures and Drawer Transitions** | Phase 8 | CSS media queries, mobile drawer | Module 52 | Module 51 | Responsive layouts implemented in CSS | **PREREQ** | Blocked by Module 52 | Mobile touch gesture testing complete. |
| **55** | **Distributed Tracing, W3C Trace Context and Search Correlation Logging** | Phase 9 | `CorrelationFilter.java`, `W3CTraceContext` | Module 22 | Module 01 | Correlation filter active in monolith | **READY** | None | Search engine MDC tracing configured. |
| **56** | **Prometheus Metrics, Micrometer Gauges and Search SLA Alert Rules** | Phase 9 | Micrometer, `prometheus-alerts-slo.yml` | Module 55 | Module 22 | Actuator prometheus endpoint active | **PREREQ** | Blocked by Module 55 | Search latency timer meters exposed. |
| **57** | **Search Analytics, Query Volume Tracking and Zero-Result Telemetry** | Phase 9 | Telemetry pipeline, analytics service | Module 56 | Module 34 | Analytics module in monolith | **PREREQ** | Blocked by Module 56 | Zero-match query logging pipeline. |
| **58** | **Search Platform Disaster Recovery, Cluster Failover and Health Probes** | Phase 9 | `LocalProjectionSearchEngine`, probes | Module 56 | Module 04 | Liveness/readiness probes configured | **PREREQ** | Blocked by Module 56 | Automatic fallback failover verified. |
| **59** | **High-Availability Chaos Engineering, Fault Injection and Outage Fallback** | Phase 9 | Chaos test framework | Module 58 | Module 47 | Chaos tests in Module 38 | **PREREQ** | Blocked by Module 58 | Zero search outage under cluster kill. |
| **60** | **Enterprise Production Readiness Audit, Cutover Runbook and Final Certification** | Phase 9 | All preceding deliverables (01–59) | Modules 01–59 | None | Full repository audit baseline | **PREREQ** | Blocked by 01–59 | All 60 modules certified and verified. |

---

## 4. Key Execution Takeaways

1. **Strict Roadmap Preservation**: All 60 canonical module names are explicitly mapped with their respective upstream hard dependencies and required repository components.
2. **Immediate Path to Module 02**: Module 02 ("OpenSearch Cluster Design and Search Infrastructure Provisioning") is fully unlocked and ready to commence immediately following Module 01 sign-off.
3. **No Premature Implementation**: Modules 02 through 60 are properly designated as unstarted, preserving absolute roadmap integrity.

