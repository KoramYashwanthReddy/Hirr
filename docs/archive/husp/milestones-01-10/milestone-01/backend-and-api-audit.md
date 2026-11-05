# Hirr Unified Search Platform (HUSP) — Module 01: Backend & API Audit

## 1. Audit Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_BACKEND_AND_API_AUDIT.md`

---

## 2. Backend Technology Stack & Architecture Conventions

The HirrApp backend architecture is based on the following verified technical baseline:

* **Language**: Java 21 LTS (`<java.version>21</java.version>`, `<release>21</release>`).
* **Framework**: Spring Boot 4.1.1 (inherited from `org.springframework.boot:spring-boot-starter-parent:4.1.1`).
* **Data Access**: Spring Data JPA with Hibernate 6.x / 7.x as the JPA persistence provider.
* **Security & Auth**: Spring Security 6.x, `spring-security-oauth2-jose`, and `io.jsonwebtoken:jjwt-api:0.12.6`.
* **Caching & Key-Value**: Spring Data Redis with Lettuce client pool (`io.lettuce:lettuce-core`), backed by in-memory fallback caches.
* **Validation**: Jakarta Bean Validation (`spring-boot-starter-validation`).
* **Boilerplate Reduction**: Project Lombok (`1.18.36`).
* **JSON Serialization**: Jackson with JavaTimeModule (`jackson-datatype-jsr310`).

---

## 3. Monolithic Search Architecture (`com.hyrrapp.modules.search`)

Within the monolith, search functionality is structured across standard Spring architectural tiers:

```
+-----------------------------------------------------------------------------------+
|                                CONTROLLER LAYER                                   |
|  - JobSearchController          (/api/v1/jobs/search, /api/v1/jobs/search/filters)|
|  - CandidateSearchController    (/api/v1/search, /api/v1/search/suggestions)      |
|  - GlobalSearchController       (/api/search/global)                              |
|  - ApplicationSearchController  (/api/applications/search)                        |
|  - InterviewSearchController    (/api/interviews/search)                          |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                                  SERVICE LAYER                                    |
|  - JobSearchServiceImpl         (Builds Specifications, executes Page queries)   |
|  - CandidateSearchServiceImpl   (Multi-entity aggregation across 4 domains)       |
|  - GlobalSearchServiceImpl      (Admin routing and audit search)                  |
|  - ApplicationSearchServiceImpl (Application pipeline state filtering)           |
|  - InterviewSearchServiceImpl   (Schedule and candidate name lookups)             |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                         SPECIFICATION & QUERY BUILDERS                            |
|  - JobSearchSpecification       (Dynamic CriteriaBuilder predicates on JobPosting)|
|  - ApplicationSpecification     (Predicates on JobApplication, Stage, Candidate)  |
|  - InterviewSpecification       (Predicates on Interview, Status, Date)           |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                              DATA PERSISTENCE LAYER                               |
|  - PostgreSQL OLTP Tables (job_postings, user_profiles, companies, skills, apps)  |
|  - user_search_histories  (Audit and recent query recording)                      |
+-----------------------------------------------------------------------------------+
```

### 3.1 Controller Tier Responsibilities
- **Request Decoding**: Controllers accept parameters via `@RequestParam` and bind complex multi-facet query parameters directly to Criteria objects (e.g. `JobSearchCriteria`).
- **Pagination & Sorting**: Defaults to Spring Data `Pageable` (`page=0, size=20, sort=postedAt,desc`). Maximum page size is typically capped at 50 or 100.
- **Response Wrapping**: Controllers return unified `ApiResponse<T>` or `ResponseEntity<ApiResponse<Page<T>>>` wrappers.

### 3.2 Service Tier Responsibilities
- **Relational Query Execution**: `JobSearchServiceImpl` constructs a composite `Specification<JobPosting>` combining 12+ potential filter predicates (title, company, location, workMode, employmentType, experienceLevel, salary, skills).
- **Multi-Category Aggregation**: `CandidateSearchServiceImpl` queries four independent repositories sequentially (`jobPostingRepository`, `companyRepository`, `userProfileRepository`, `skillRepository`) to assemble composite search results for the universal search bar.
- **Recent Search Management**: Records user queries in `UserSearchHistory` on every execution, maintaining an LRU-like history of recent terms per authenticated user.

### 3.3 Limitations of the Monolithic Search Implementation
1. **Unindexed SQL Wildcards**: Predicates rely on `builder.like(builder.lower(...), "%" + term.toLowerCase() + "%")`. In PostgreSQL, leading wildcards (`%term%`) prevent standard B-tree index utilization, forcing full sequential table scans.
2. **Expensive Facet Counting**: `JobSearchServiceImpl.getFilterSummary()` executes multiple parallel `COUNT(DISTINCT ...)` queries against primary transactional tables to calculate facet tallies (e.g., jobs per work mode or experience level), degrading OLTP database throughput.
3. **No Typo Tolerance or Fuzzy Matching**: SQL `LIKE` cannot match misspelled queries, synonyms, or phonetic variations (e.g., searching for "Postgre" fails to return "PostgreSQL").
4. **No Advanced Relevance Ranking**: Relevance is limited to crude sorting (`posted_at DESC` or exact string equality). Multi-field boosting, term frequency (TF), and inverse document frequency (IDF) are absent.

---

## 4. Standalone Microservice Architecture (`services/hyrrapp-search-service`)

Developed as an independent prototype on Port 8088, `hyrrapp-search-service` establishes the foundation for HUSP:

### 4.1 Non-Authoritative Read-Model Projection Pattern
- Search does **not** own primary business entities.
- Maintains dedicated read-model projections (`JobSearchProjection`, `CompanySearchProjection`, `CandidateSearchProjection`).
- Does **not** execute updates against source services.

### 4.2 Dual-Engine Query Abstraction
- Defined by the `SearchEngine` interface:
  - `queryJobs(JobSearchCriteria criteria, Pageable pageable)`
  - `queryCompanies(CompanySearchCriteria criteria, Pageable pageable)`
  - `queryCandidates(CandidateSearchCriteria criteria, Pageable pageable)`
  - `getJobFacets(JobSearchCriteria criteria)`
  - `suggest(String prefix, String category, int limit)`
- Implementations:
  1. `LocalProjectionSearchEngine`: In-memory / JPA fallback engine. Tokenizes incoming terms, performs word-boundary relevance scoring, and applies facet bucket aggregation. Runs without external dependencies.
  2. `ElasticsearchSearchEngine`: Intended for external search clusters. Configured via `hyrrapp.search.elasticsearch.enabled`, but currently stubbed with HTTP REST template and disabled by default.

### 4.3 Asynchronous Event Ingestion & Deduplication
- Exposes `POST /internal/v1/search/events` for receiving domain events:
  - `JobPostingPublishedEvent` -> Creates/updates `JobSearchProjection`.
  - `JobPostingClosedEvent` -> Flags job projection as `CLOSED` (immediately hiding from discovery).
  - `CompanyUpdatedEvent` -> Updates company name, logo, size, and verification status.
  - `ProfileUpdatedEvent` -> Updates candidate skills, headline, experience years.
- Idempotency is enforced by inserting event IDs into `search_inbox_events`. If an event ID already exists, the event is acknowledged and safely ignored without duplicate indexing.

---

## 5. Existing Search APIs Comprehensive Inventory

The technical audit identified the following verified search-related REST endpoints across the codebase:

| HTTP Method | Path | Controller | Authorization | Status | Purpose |
|---|---|---|---|---|---|
| `GET` | `/api/v1/search` | `CandidateSearchController` / `GlobalSearchController` | Public / Authenticated | Active | Multi-category universal search across Jobs, People, Companies, Templates |
| `GET` | `/api/v1/search/suggestions` | `CandidateSearchController` / `GlobalSearchController` | Public | Active | Autocomplete typeahead suggestions across categories |
| `GET` | `/api/v1/search/recent` | `CandidateSearchController` / `GlobalSearchController` | `authenticated()` | Active | Retrieves current user's recent search history terms |
| `POST` | `/api/v1/search/recent` | `CandidateSearchController` / `GlobalSearchController` | `authenticated()` | Active | Persists a new query term to user's search history |
| `DELETE` | `/api/v1/search/recent` | `CandidateSearchController` / `GlobalSearchController` | `authenticated()` | Active | Clears current user's search history |
| `GET` | `/api/v1/search/jobs` | `hyrrapp-search-service:GlobalSearchCtrl` | Public | Active (8088) | Standalone faceted job search |
| `GET` | `/api/v1/search/companies` | `hyrrapp-search-service:GlobalSearchCtrl` | Public | Active (8088) | Standalone verified company discovery |
| `GET` | `/api/v1/search/candidates` | `hyrrapp-search-service:GlobalSearchCtrl` | `RECRUITER`, `COMPANY_ADMIN`, `ADMIN` | Active (8088) | Sourced talent discovery with privacy protection |
| `GET` | `/api/v1/jobs/search` | `JobSearchController` | Public | Active (Monolith) | Comprehensive faceted job search with filter counts |
| `GET` | `/api/v1/jobs/search/filters` | `JobSearchController` | Public | Active (Monolith) | Dynamic facet counts and filter summary for jobs |
| `GET` | `/api/v1/jobs/search/suggestions` | `JobSearchController` | Public | Active (Monolith) | Job title and skill suggestions |
| `GET` | `/api/search/global` | `GlobalSearchController` | `ADMIN`, `SUPER_ADMIN` | Active (Monolith) | Administrative navigation and audit search |
| `GET` | `/api/applications/search` | `ApplicationSearchController` | `authenticated()` | Active (Monolith) | Recruiter application pipeline search |
| `GET` | `/api/interviews/search` | `InterviewSearchController` | `authenticated()` | Active (Monolith) | Interview round and candidate session search |
| `POST` | `/internal/v1/search/index` | `InternalSearchController` | `ROLE_INTERNAL_SERVICE` | Active (8088) | Synchronous entity projection indexing |
| `POST` | `/internal/v1/search/reindex` | `InternalSearchController` | `ROLE_INTERNAL_SERVICE` | Active (8088) | Trigger bulk reindexing from authoritative stores |
| `POST` | `/internal/v1/search/events` | `InternalSearchController` | `ROLE_INTERNAL_SERVICE` | Active (8088) | Ingest asynchronous domain event payload |

---

## 6. DTO Schemas & Data Contracts

The existing backend uses strongly-typed DTOs that provide an immediate contract baseline:

1. **`CandidateSearchDtos`**:
   ```java
   public record UniversalSearchResponse(
       String query,
       long totalMatches,
       List<JobSearchResultDto> jobs,
       List<CompanySearchResultDto> companies,
       List<CandidateSearchResultDto> candidates,
       List<ResumeTemplateDto> templates
   ) {}
   ```
2. **`JobSearchResultDto`**:
   ```java
   public record JobSearchResultDto(
       Long id,
       String title,
       String companyName,
       Long companyId,
       String companyLogoUrl,
       String location,
       String workMode,
       String employmentType,
       String experienceLevel,
       Integer salaryMin,
       Integer salaryMax,
       String currency,
       List<String> skills,
       LocalDateTime postedAt,
       boolean easyApply,
       int applicantCount
   ) {}
   ```
3. **`JobSearchFilterSummaryDto`**:
   ```java
   public record JobSearchFilterSummaryDto(
       Map<String, Long> workModes,
       Map<String, Long> employmentTypes,
       Map<String, Long> experienceLevels,
       Map<String, Long> locations,
       Map<String, Long> departments,
       SalaryBoundsDto salaryBounds
   ) {}
   ```

---

## 7. Exception Handling & Validation Patterns

### 7.1 Exception Handling
- Monolith handles errors via `@RestControllerAdvice` (`GlobalExceptionHandler.java`), returning standardized `ApiResponse<Void>`:
  ```json
  {
    "success": false,
    "message": "Validation failed for request parameters",
    "errorCode": "VALIDATION_ERROR",
    "timestamp": "2026-11-01T19:50:00Z",
    "errors": [
      {"field": "query", "message": "Search query must not exceed 255 characters"}
    ]
  }
  ```
- Common exceptions:
  - `ResourceNotFoundException` -> HTTP 404
  - `UnauthorizedException` -> HTTP 401
  - `AccessDeniedException` -> HTTP 403
  - `IllegalArgumentException` / `MethodArgumentNotValidException` -> HTTP 400
  - `RateLimitExceededException` -> HTTP 429

### 7.2 Validation Conventions
- Inputs are validated using Jakarta Validation constraints (`@NotBlank`, `@Size(max = 255)`, `@Min(0)`, `@Max(100)`).
- Pagination parameters are bound via Spring Data `Pageable` and defensively bounded (`Math.min(size, 100)`).

---

## 8. Verified Backend Gaps for HUSP

1. **No OpenSearch High-Level Client**:
   - The backend completely lacks the OpenSearch Java SDK (`opensearch-java` or `spring-data-opensearch`). Neither Maven POM references OpenSearch.
2. **No Kafka Event Consumer**:
   - `hyrrapp-search-service` has no Kafka listener annotations (`@KafkaListener`) or Kafka dependencies (`spring-kafka`). Event synchronization relies on HTTP REST calls.
3. **Absence of Transactional Outbox for Search**:
   - While `recruitment_transactional_outbox` exists for recruitment workflow events (`V103_1`), there is no unified outbox capturing entity mutations across jobs, profiles, and companies specifically for search projection updates.
4. **Relational Search Inefficiencies**:
   - Monolithic search endpoints still rely on `JobSearchSpecification` which generates inefficient PostgreSQL `LIKE '%term%'` queries.
5. **Lack of Search Query Caching**:
   - Neither the monolith nor the standalone service leverages Redis caching for frequent search queries or facet counts (`CACHE_TYPE: none` by default).

