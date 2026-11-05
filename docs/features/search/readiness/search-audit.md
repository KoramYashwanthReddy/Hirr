# MODULE 39 — SEARCH SERVICE, ELASTICSEARCH & GLOBAL FACETED SEARCH AUDIT

## 1. Executive Summary

HirrApp currently implements search capabilities across multiple monolithic controllers and service components, primarily:
1. `JobSearchController` (`/api/v1/jobs/search`, `/api/v1/jobs`, `/api/v1/jobs/search/filters`, `/api/v1/jobs/search/suggestions`).
2. `CandidateSearchController` (`/api/v1/search`, `/api/v1/search/suggestions`, `/api/v1/search/recent`).
3. `GlobalSearchController` (`/api/search/global`, `/api/search/admin`, `/api/search/query` - restricted to `ADMIN`/`SUPER_ADMIN`).
4. `ApplicationSearchController` (`/api/applications/search`).
5. `InterviewSearchController` (`/api/interviews/search`).

The existing backend does not have an external Elasticsearch cluster deployed or configured. Searches are currently performed via direct SQL queries and JPA repository joins (`JobPostingRepository`, `CompanyRepository`, `UserProfileRepository`, `SkillRepository`, `UserSearchHistoryRepository`). This design causes database load, prevents scalable full-text relevance tuning, and limits faceted search efficiency.

To fulfill Module 39, we extract and establish **`hyrrapp-search-service`** on **Port 8088** as an independently deployable microservice within the microservices aggregator reactor (`services/pom.xml`). The service maintains decoupled searchable projections (`JobSearchProjection`, `CompanySearchProjection`, `CandidateSearchProjection`) synchronized via domain events, provides global search, faceted filtering, autocomplete suggestions, and strict RBAC/privacy controls, and features a dual-engine architecture: an Elasticsearch-compatible query interface with resilient local indexing fallback.

---

## 2. Existing Search Architecture & Relevant Components

### 2.1 Monolith Classes
* **Controllers**:
  * `com.hyrrapp.modules.search.controller.JobSearchController`: Job discovery, criteria filters, autocomplete, bookmarks.
  * `com.hyrrapp.modules.search.controller.CandidateSearchController`: Candidate and global search mounted at `/api/v1/search`, recent searches, and multi-category suggestions.
  * `com.hyrrapp.modules.search.controller.GlobalSearchController`: Superadmin system navigation and audit log search.
  * `com.hyrrapp.modules.search.controller.ApplicationSearchController`: Recruiter/applicant application pipeline search.
  * `com.hyrrapp.modules.search.controller.InterviewSearchController`: Scheduled interview session search.
* **Services**:
  * `com.hyrrapp.modules.search.service.impl.JobSearchServiceImpl`: Multi-criteria JPA specification/SQL search.
  * `com.hyrrapp.modules.search.service.impl.CandidateSearchServiceImpl`: Searches across `JOBS`, `COMPANIES`, `PEOPLE`, `SKILLS`, and `RESUME_TEMPLATES`.
  * `com.hyrrapp.modules.search.service.impl.GlobalSearchServiceImpl`: In-memory and SQL search for administrative entities and navigation shortcuts.
* **Entities & Repositories**:
  * `com.hyrrapp.modules.search.entity.UserSearchHistory`: Stores recent user query terms with category and timestamp.
  * `com.hyrrapp.modules.search.repository.UserSearchHistoryRepository`: CRUD for search history.

### 2.2 Frontend Consumers
* `src/main/resources/static/app/user/search/search.api.js`: Dispatches queries to `/api/v1/search`, `/api/v1/search/suggestions`, and `/api/v1/search/recent`.
* `src/main/resources/static/app/user/layout/topbar/topbar.js`: Global topbar search input with live autocomplete and recent search drawer.
* `src/main/resources/static/app/user/network/network.api.js`: Calls `/api/v1/search?type=CANDIDATE` for talent discovery.
* `src/main/resources/static/app/user/jobs/jobs.api.js`: Dispatches job search and filter queries.

---

## 3. Existing Search Endpoints Inventory

| Method | Endpoint | Monolith Controller | Authorization | Purpose |
|---|---|---|---|---|
| `GET` | `/api/v1/search` | `CandidateSearchController` | Public / Authenticated | Multi-category search (Jobs, Companies, People, Skills, Templates) |
| `GET` | `/api/v1/search/suggestions` | `CandidateSearchController` | Public | Autocomplete suggestions across categories |
| `GET` | `/api/v1/search/recent` | `CandidateSearchController` | Authenticated | User's recent search queries |
| `POST` | `/api/v1/search/recent` | `CandidateSearchController` | Authenticated | Save query to recent searches |
| `DELETE` | `/api/v1/search/recent` | `CandidateSearchController` | Authenticated | Clear user's recent searches |
| `GET` | `/api/v1/jobs/search` | `JobSearchController` | Public | Multi-facet job search with salary, mode, type, skills |
| `GET` | `/api/v1/jobs/search/filters` | `JobSearchController` | Public | Facet counts and available filter criteria for jobs |
| `GET` | `/api/v1/jobs/search/suggestions` | `JobSearchController` | Public | Job title / skill autocomplete suggestions |
| `GET` | `/api/search/global` | `GlobalSearchController` | `ADMIN`, `SUPER_ADMIN` | Internal navigation and administrative audit search |

---

## 4. Existing Indexes and Mappings

* **Elasticsearch**: No Elasticsearch indexes or cluster mappings currently exist in the codebase.
* **Database**: Indexes exist in PostgreSQL on `job_postings`, `companies`, `user_profiles`, `skills`, and `user_search_history`.
* **Required Projections**:
  * `jobs_search`: Indexed projection of active, published job postings with tokenized titles, skills, company name, location, and facets.
  * `companies_search`: Indexed projection of verified, active public company profiles.
  * `candidates_search`: Authorized recruiter-facing talent projection with privacy boundary compliance (excluding private resumes and contact details).

---

## 5. Search Data Sources & Ownership

* **Authoritative Services**:
  * **Jobs Service**: Owns canonical job postings, lifecycle state (`ACTIVE`, `DRAFT`, `CLOSED`), salary, requirements, and company association.
  * **Company Service**: Owns canonical company profiles, verification status, industry, location, and brand assets.
  * **Profile Service**: Owns canonical candidate profiles, skills, headline, experience, and profile privacy preferences.
* **Search Projections**:
  * `hyrrapp-search-service` maintains searchable read-models. It does NOT own or mutate the authoritative business records.
  * Search projections are populated via asynchronous domain events (`JobPostingPublishedEvent`, `JobPostingClosedEvent`, `CompanyUpdatedEvent`, `ProfileUpdatedEvent`) and administrative reindex sync endpoints.

---

## 6. Authorization and Tenant Boundaries

* **Public Job Search**: Accessible without authentication; returns only published, non-expired jobs (`status = 'ACTIVE'`).
* **Public Company Search**: Accessible without authentication; returns only active, verified public company profiles.
* **Talent/Candidate Search**: Strictly restricted to recruiters, company owners, and hiring managers (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`).
* **Privacy Controls**: Excludes candidates with private profiles or candidates without public discovery enabled. Never returns private phone numbers, physical addresses, resumes, or confidential notes in search responses.
* **Admin Search**: Restricted to `ROLE_ADMIN` and `ROLE_SUPER_ADMIN`.

---

## 7. Performance & Reliability Gaps

1. **Database Bottlenecks**: Relational SQL `LIKE '%query%'` queries on PostgreSQL cause table scans and degrade performance under high concurrency.
2. **Missing Facet Optimization**: Facet aggregation queries run expensive `COUNT(DISTINCT ...)` queries against primary relational tables.
3. **No Resilient Search Fallback**: If an external search cluster fails or is unreachable, the system lacks an isolated fallback mechanism.
4. **Lack of Independent Deployment**: Search code is embedded in the monolith, meaning search updates require a monolith redeployment.

---

## 8. Service Boundary & Migration Plan

1. **Create `services/hyrrapp-search-service`**:
   - Port 8088.
   - Independent Spring Boot 4.1.1 microservice.
   - Dual-engine architecture: Elasticsearch client integration with local in-memory/JPA projection fallback.
   - REST endpoints:
     - `GET /api/v1/search`: Unified global search with category filtering.
     - `GET /api/v1/search/jobs`: Dedicated job search with multi-facet filters.
     - `GET /api/v1/search/companies`: Public company search.
     - `GET /api/v1/search/candidates`: Recruiter talent search with strict RBAC.
     - `GET /api/v1/search/facets`: Facet aggregation.
     - `GET /api/v1/search/suggestions`: Fast autocomplete across entities.
     - `GET /api/v1/search/recent`, `POST /api/v1/search/recent`, `DELETE /api/v1/search/recent`: Search history.
     - `POST /internal/v1/search/reindex`: Administrative reindexing endpoint.
2. **Gateway Integration**:
   - Add `cutoverSearch` property to `hyrrapp-gateway`.
   - Update `GatewayRouteRegistry` and `GatewayProperties` to route `/api/v1/search/**` to `search` (Port 8088) with instant reversibility.
3. **Event-Driven Ingestion**:
   - Ingest job, company, and profile change events with transactional inbox deduplication.
4. **Verification**:
   - Comprehensive unit, integration, and architecture tests with ZERO access to PostgreSQL port 5432.
