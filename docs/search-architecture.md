# MODULE 39 — SEARCH SERVICE ARCHITECTURE & DATA BOUNDARIES

## 1. System Context & Service Boundaries

`hyrrapp-search-service` is an independently deployable microservice within the HirrApp ecosystem (Port 8088). Its primary responsibility is providing low-latency, scalable, multi-tenant, faceted search capabilities across jobs, companies, skills, and authorized talent.

### 1.1 Non-Authoritative Read-Model Projection
* **Jobs Service**: Authoritative source of canonical job postings, lifecycle state (`ACTIVE`, `DRAFT`, `CLOSED`), compensation, requirements, and applications.
* **Company Service**: Authoritative source of company profiles, legal verification, size, and brand metadata.
* **Profile Service**: Authoritative source of candidate profiles, skills, education, experience, and profile privacy preferences.
* **Search Service**: Maintains searchable read-model projections (`JobSearchProjection`, `CompanySearchProjection`, `CandidateSearchProjection`). It does **NOT** own canonical business records and never mutates source service records.

```
+-----------------------------------------------------------------------------------+
|                                 API GATEWAY (8080)                                |
|  - Rate Limiting Tier: 'search' (30 req/min, burst 45)                           |
|  - Inbound route: /api/v1/search/** -> http://localhost:8088                      |
|  - Instant Reversibility Flag: hyrrapp.gateway.cutoverSearch                      |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                            HYRRAPP-SEARCH-SERVICE (8088)                          |
|                                                                                   |
|  +--------------------+   +-----------------------+   +------------------------+  |
|  |  GlobalSearchCtrl  |   | InternalSearchCtrl    |   | SearchSecurityConfig   |  |
|  +--------------------+   +-----------------------+   +------------------------+  |
|            |                         |                            |               |
|            +-------------------------+----------------------------+               |
|                                      v                                            |
|                        +---------------------------+                              |
|                        |       SearchService       |                              |
|                        +---------------------------+                              |
|                                      |                                            |
|                                      v                                            |
|                        +---------------------------+                              |
|                        |       SearchEngine        |                              |
|                        +---------------------------+                              |
|                             /                 \                                   |
|                            v                   v                                  |
|               +-----------------------+   +-----------------------+               |
|               |  Elasticsearch Engine |   | LocalProjectionEngine |               |
|               |  (Primary Cluster)    |   | (Resilient Fallback)  |               |
|               +-----------------------+   +-----------------------+               |
|                                                       |                           |
|                                                       v                           |
|                                           +-----------------------+               |
|                                           | Search Projections DB |               |
|                                           | (H2 / PostgreSQL)     |               |
|                                           +-----------------------+               |
+-----------------------------------------------------------------------------------+
                                          ^
                                          | (Asynchronous Kafka Domain Events)
+-----------------------+   +-----------------------+   +-----------------------+
|      Jobs Service     |   |    Company Service    |   |    Profile Service    |
| JobPostingPublished   |   | CompanyUpdatedEvent   |   | ProfileUpdatedEvent   |
| JobPostingClosed      |   | CompanyVerifiedEvent  |   | PrivacyChangedEvent   |
+-----------------------+   +-----------------------+   +-----------------------+
```

---

## 2. Dual-Engine Architecture & Fault-Tolerance

1. **Primary Search Engine (Elasticsearch)**:
   - When `hyrrapp.search.elasticsearch.enabled = true`, requests are translated into optimized Elasticsearch multi-match queries with field boosting (`title^4`, `skills^3`, `companyName^2`, `description^1`), keyword term filtering, and aggregation buckets.
2. **Resilient Local Projection Engine**:
   - When Elasticsearch is not configured, disabled (`enabled = false`), or experiencing a transient cluster outage, `LocalProjectionSearchEngine` transparently serves queries directly from the localized search projection repositories.
   - Provides BM25-like token relevance scoring, exact faceted filtering, candidate privacy masking, and instant zero-latency test execution without external daemon dependencies.
3. **Graceful Degradation Invariant**:
   - A search engine outage or indexing backlog never cascades to block job postings, candidate applications, or company profile updates in authoritative services.

---

## 3. Data Synchronization & Consistency Model

* **Event-Driven Synchronization**:
  - `JobPostingPublishedEvent` -> Index new job projection.
  - `JobPostingClosedEvent` -> Transition job projection status to `CLOSED` (immediately hides from candidate discovery).
  - `CompanyUpdatedEvent` -> Update company projection details.
  - `ProfileUpdatedEvent` -> Ingest candidate public skills and title while honoring privacy preferences (`searchable`, `public_profile`).
* **Transactional Inbox & Deduplication**:
  - All incoming domain events pass through `search_inbox_events`.
  - Duplicated event deliveries are matched on `id` and skipped idempotently without duplicate indexing overhead.
* **Bulk Reindexing Workflow**:
  - Accessible via authenticated internal endpoint `POST /internal/v1/search/reindex`.
  - Supports scoped reindexing: `JOBS`, `COMPANIES`, `CANDIDATES`, or `ALL`.
  - Bounded memory footprint via streaming iteration and non-blocking background execution.

---

## 4. Multi-Tenant Isolation & Privacy Safeguards

* **Strict Recruiter Talent Authorization**:
  - Candidate talent search (`GET /api/v1/search/candidates`) requires authenticated users with `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, or `ROLE_SUPER_ADMIN`.
  - Unauthenticated requests or candidates attempting to search peers are rejected with `403 Forbidden`.
* **Zero Private Data Leakage**:
  - Candidate search projections contain only public professional information: full name, headline, location, skills, experience years, and current company.
  - Resumes, uploaded PDFs, private phone numbers, physical residential addresses, and interview feedback notes are **never** indexed in search projections.
