# Hirr Unified Search Platform (HUSP) — Module 01: Repository Inventory

## 1. Inventory Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_REPOSITORY_INVENTORY.md`

---

## 2. Root Repository Structure

The HirrApp repository (`careertrack-backend`) is organized as follows:

```
careertrack-backend/
├── .github/                      # CI/CD workflows and security scans
│   └── workflows/
│       ├── build-and-test.yml
│       ├── microservices-ci.yml
│       └── security-analysis.yml
├── .mvn/                         # Maven wrapper configurations
├── deploy/                       # Kubernetes manifests and egress configs
│   ├── egress/                   # Squid proxy egress filtering configs
│   └── k8s/                      # Kubernetes deployment and service descriptors
├── docs/                         # Canonical architectural, audit, and design documentation
│   ├── api-governance/           # API versioning and deprecation governance
│   ├── architecture/             # Architecture specifications and domain design
│   ├── audits/                   # Verification matrices and audit registers
│   ├── husp/                     # Hirr Unified Search Platform documentation
│   │   └── module-01/            # Module 01 audit and discovery deliverables
│   └── subscription/             # Subscription and entitlement documentation
├── frontend/                     # Pure HTML5, CSS3, and Vanilla JavaScript frontend
│   ├── app/                      # Role-specific application interfaces
│   │   ├── admin/                # Platform administrator portal
│   │   ├── common/               # Shared modals, dialogs, and components
│   │   ├── company-admin/        # Company administrator portal
│   │   ├── company-owner/        # Company owner business portal
│   │   ├── hiring-manager/       # Hiring manager requisition portal
│   │   ├── interviewer/          # Interviewer assessment portal
│   │   ├── recruiter/            # Recruiter talent sourcing & pipeline
│   │   ├── superadmin/           # Superadmin system operations portal
│   │   └── user/                 # Candidate & general user application
│   │       ├── jobs/             # Job discovery and search view
│   │       ├── layout/           # Global topbar, sidebar, footer layouts
│   │       │   └── topbar/       # Global search input & autocomplete drawer
│   │       └── search/           # Multi-category universal search page
│   ├── assets/                   # Static images, icons, and SVG illustrations
│   ├── auth/                     # Authentication screens (login, register, OTP)
│   ├── css/                      # Global theme and reset styles
│   ├── js/                       # Core client libraries and API clients
│   └── tests/                    # Frontend integration and DOM test scripts
├── scripts/                      # Operational automation scripts (backup, recovery, smoke-tests)
├── services/                     # Microservices aggregator reactor (Maven parent)
│   ├── hyrrapp-common/           # Shared cross-cutting library (auth, events, tenant, errors)
│   ├── hyrrapp-gateway/          # Edge routing and security reverse proxy (Port 8080)
│   ├── hyrrapp-notification-service/ # Email, SMS, Webhook notifications (Port 8082)
│   ├── hyrrapp-billing-service/  # Invoicing, subscriptions, plan catalog (Port 8083)
│   ├── hyrrapp-identity-service/ # SSO, OAuth2, 2FA, identity providers (Port 8084)
│   ├── hyrrapp-profile-service/  # Candidate profiles, resumes, skills (Port 8085)
│   ├── hyrrapp-company-service/  # Company profiles, verification, branding (Port 8086)
│   ├── hyrrapp-interview-service/# Interviews, calendars, scorecards (Port 8087)
│   ├── hyrrapp-search-service/   # Standalone search service prototype (Port 8088)
│   ├── hyrrapp-social-service/   # Network connections, follows, feeds (Port 8089)
│   ├── hyrrapp-messaging-service/# Direct messaging & conversations (Port 8090)
│   ├── hyrrapp-recommendation-service/ # Candidate-job deterministic scoring (Port 8091)
│   ├── hyrrapp-governance-service/     # Audit logging, policy compliance (Port 8092)
│   ├── hyrrapp-jobs-service/     # Job posting lifecycle & syndication (Port 8093)
│   ├── hyrrapp-applications-service/   # Job application pipeline & stages (Port 8094)
│   └── pom.xml                   # Microservices reactor parent POM
├── src/                          # Monolithic application source tree
│   ├── main/
│   │   ├── java/com/hyrrapp/     # Java 21 Spring Boot core monolith
│   │   │   ├── common/           # Monolith shared utilities and filters
│   │   │   ├── config/           # Spring Security, Redis, Web MVC configurations
│   │   │   ├── gateway/          # Monolith internal edge filters
│   │   │   └── modules/          # 30+ domain modules (auth, jobs, candidate, search, etc.)
│   │   └── resources/            # Configs, SQL schema, email templates, alert rules
│   │       ├── db/manual/        # Versioned manual SQL migrations (V100_1... to V134_1...)
│   │       ├── templates/email/  # 30+ responsive HTML email notification templates
│   │       ├── application.yaml  # Primary Spring Boot configuration
│   │       └── schema.sql        # Authoritative master PostgreSQL DDL (513 KB)
│   └── test/                     # Monolith test suite (700 test source files)
├── docker-compose.yml            # Monolith local stack (Postgres 5432, Redis 6379, Backend 8080)
├── docker-compose.microservices.yml # Microservices stack (Postgres 5433, Redis 6380, Kafka 9094, Gateway 8080)
├── Dockerfile                    # Multi-stage production container build for monolith
├── pom.xml                       # Root Maven build descriptor (Java 21, Spring Boot 4.1.1)
└── README.md                     # Project overview and setup documentation
```

---

## 3. Maven Build Structure & Dependencies

### 3.1 Root Maven POM (`pom.xml`)
* **Group ID**: `com.hyrrapp`
* **Artifact ID**: `hyrrapp`
* **Version**: `0.0.1-SNAPSHOT`
* **Parent POM**: `org.springframework.boot:spring-boot-starter-parent:4.1.1`
* **Compiler Target**: Java 21 (`<java.version>21</java.version>`)
* **Lombok Version**: `1.18.36`
* **Core Dependencies**:
  - `spring-boot-starter-webmvc` (MVC REST framework)
  - `spring-boot-starter-data-jpa` (Hibernate ORM and repository layer)
  - `spring-boot-starter-security` & `spring-security-oauth2-jose` (Security and JWT validation)
  - `spring-boot-starter-validation` (Jakarta Validation)
  - `spring-boot-starter-data-redis` (Redis client and caching)
  - `spring-boot-starter-websocket` (STOMP and real-time messaging)
  - `spring-boot-starter-actuator` & `micrometer-registry-prometheus` (Observability)
  - `io.jsonwebtoken:jjwt-api:0.12.6` (JWT generation and token parsing)
  - `org.postgresql:postgresql` (PostgreSQL runtime JDBC driver)
* **Testing Dependencies**:
  - `spring-boot-starter-test` (JUnit 5, Mockito, AssertJ)
  - `com.h2database:h2` (In-memory test database)
  - `org.testcontainers:postgresql:1.20.4` (Isolated containerized test database)
* **Static Resources Mapping**:
  - Resources plugin copies `frontend/` to `target/classes/static` during compilation, serving static assets directly from Spring Boot.
* **SBOM Plugin**: `org.cyclonedx:cyclonedx-maven-plugin:2.9.1` generates CycloneDX 1.6 software bill of materials.

### 3.2 Microservices Aggregator Reactor (`services/pom.xml`)
* **Group ID**: `com.hyrrapp.services`
* **Artifact ID**: `hyrrapp-services-aggregator`
* **Packaging**: `pom`
* **Version**: `0.0.1-SNAPSHOT`
* **Submodules**: 15 independently deployable microservices.
* **Shared Library**: `hyrrapp-common` encapsulates common error handling, tenant context, security filters, and W3C trace context.

---

## 4. Backend Search Packages & Classes

### 4.1 Monolith Search Package (`src/main/java/com/hyrrapp/modules/search`)
* `controller/`:
  - `JobSearchController.java`: Endpoints `/api/v1/jobs/search`, `/api/v1/jobs`, `/api/v1/jobs/search/filters`, `/api/v1/jobs/search/suggestions`.
  - `CandidateSearchController.java`: Endpoints `/api/v1/search`, `/api/v1/search/suggestions`, `/api/v1/search/recent`.
  - `GlobalSearchController.java`: Endpoint `/api/search/global` (restricted to `ROLE_ADMIN` and `ROLE_SUPER_ADMIN`).
  - `ApplicationSearchController.java`: Endpoint `/api/applications/search`.
  - `InterviewSearchController.java`: Endpoint `/api/interviews/search`.
* `criteria/`:
  - `JobSearchCriteria.java`: Multi-parameter job filter model (keywords, location, workMode, employmentType, experienceLevel, salaryMin, salaryMax, companyId, skillNames).
  - `ApplicationSearchCriteria.java`: Application pipeline filter model.
  - `InterviewSearchCriteria.java`: Interview scheduling filter model.
* `dto/`:
  - `CandidateSearchDtos.java`: Composite DTO for candidate search responses, profile cards, and faceted buckets.
  - `JobSearchResultDto.java`: Job search result card representation.
  - `JobSearchFilterSummaryDto.java`: Aggregated facet counts (work modes, experience levels, salary ranges, departments).
  - `JobSearchSuggestionDto.java`: Typeahead suggestion item (title, category, matches).
  - `GlobalSearchResponse.java` & `GlobalSearchResultDto.java`: Multi-domain unified search payload.
* `entity/`:
  - `UserSearchHistory.java`: JPA entity mapped to table `user_search_histories`.
* `repository/`:
  - `UserSearchHistoryRepository.java`: CRUD operations for user search terms.
* `service/` & `service/impl/`:
  - `JobSearchService.java` / `JobSearchServiceImpl.java`: Relational search execution using JPA `JobSearchSpecification`.
  - `CandidateSearchService.java` / `CandidateSearchServiceImpl.java`: Multi-domain relational querying across jobs, companies, candidates, skills.
  - `GlobalSearchService.java` / `GlobalSearchServiceImpl.java`: Administrative entity navigation and search.
  - `ApplicationSearchService.java` / `ApplicationSearchServiceImpl.java`: Pipeline application search.
  - `InterviewSearchService.java` / `InterviewSearchServiceImpl.java`: Interview query execution.
* `specification/`:
  - `JobSearchSpecification.java`: Complex dynamic JPA Criteria query builder for jobs.
  - `ApplicationSpecification.java`: Criteria builder for applications.
  - `InterviewSpecification.java`: Criteria builder for interviews.

### 4.2 Standalone Search Service (`services/hyrrapp-search-service`)
* `com.hyrrapp.search.controller`:
  - `GlobalSearchController.java`: Public search ingress on port 8088.
  - `InternalSearchController.java`: Internal reindexing and domain event ingestion.
* `com.hyrrapp.search.engine`:
  - `SearchEngine.java`: Generic search engine interface.
  - `LocalProjectionSearchEngine.java`: Resilient in-memory/JPA projection implementation.
  - `ElasticsearchSearchEngine.java`: Elasticsearch HTTP client implementation (disabled by default).
* `com.hyrrapp.search.model`:
  - `JobSearchProjection.java`: Read-model entity for jobs.
  - `CompanySearchProjection.java`: Read-model entity for verified companies.
  - `CandidateSearchProjection.java`: Read-model entity for public candidate talent.
  - `SearchRecentHistory.java`: Search history entity.
  - `SearchInboxEvent.java`: Event deduplication entity.
* `com.hyrrapp.search.service`:
  - `SearchService.java` / `SearchServiceImpl.java`: Core query orchestration and delegation.
  - `SearchIndexingService.java` / `SearchIndexingServiceImpl.java`: Domain event ingestion and projection updates.

---

## 5. Frontend Search Directory & Interfaces

The frontend codebase is located at `frontend/`:

* **Global Search Topbar**:
  - `frontend/app/user/layout/topbar/topbar.html`: Contains `#usr-global-search` input field with `?K` shortcut indicator.
  - `frontend/app/user/layout/topbar/topbar.css`: Styles search input container, dropdown, and keyboard badges.
  - `frontend/app/user/layout/topbar/topbar.js`: Initializes global search, binds keyboard shortcuts, debounces inputs (300ms), dispatches autocomplete queries to `/api/v1/search/suggestions`, manages recent searches in `localStorage` and `/api/v1/search/recent`.
* **Universal Search Page**:
  - `frontend/app/user/search/search.html`: Multi-category tabbed search interface (All, Jobs, People, Companies, Templates).
  - `frontend/app/user/search/search.css`: Full responsive styling, sidebar filter drawers, card layouts.
  - `frontend/app/user/search/search.js`: State manager for query terms, active tab, active filters, pagination, and DOM rendering.
  - `frontend/app/user/search/search.api.js`: API client calling `/api/v1/search`.
* **Job Discovery Interface**:
  - `frontend/app/user/jobs/jobs.html`: Dedicated job listing and faceted discovery page.
  - `frontend/app/user/jobs/jobs.js`: Handles salary range sliders, work mode checkboxes, department filters.
  - `frontend/app/user/jobs/jobs.api.js`: Dispatches queries to `/api/v1/jobs/search` and `/api/v1/jobs/search/filters`.
* **Recruiter Talent Discovery**:
  - `frontend/app/user/network/network.api.js`: Dispatches candidate searches with query parameter `type=CANDIDATE`.

---

## 6. Database Migrations & Schemas

1. **Master Monolith Schema (`src/main/resources/schema.sql`)**:
   - Size: 513,179 bytes (9,617 lines).
   - Contains DDL for 410 tables and indexes.
   - Includes `user_search_histories` (Line 8693) and index `idx_user_search_hist_user`.
   - Executed on startup via `spring.sql.init.mode=always` with delimiter `^^^`.
2. **Versioned Migration Scripts (`src/main/resources/db/manual/`)**:
   - 35+ versioned SQL migration scripts covering advanced features (`V100_1...` to `V134_1...`).
   - Notable recent scripts: `V109_1__recruitment_caching_and_performance_optimization.sql`, `V134_1__distributed_cache_strategy_and_invalidation.sql`.
3. **Standalone Search Microservice Schema (`services/hyrrapp-search-service/src/main/resources/schema.sql`)**:
   - Size: 2,695 bytes (78 lines).
   - Defines read-model tables: `search_job_projections`, `search_company_projections`, `search_candidate_projections`, `search_recent_history`, `search_inbox_events`.
   - Defines B-tree indexes on `status`, `company_id`, `work_mode`, `employment_type`, and `searchable`.

---

## 7. Infrastructure & Deployment Files

* `docker-compose.yml`:
  - Runs PostgreSQL 16 on `127.0.0.1:5432`.
  - Runs Redis 7 Alpine on `127.0.0.1:6379`.
  - Builds and executes `backend` (port 8080) and `frontend` (port 3000).
* `docker-compose.microservices.yml`:
  - Runs PostgreSQL 16 on `127.0.0.1:5433` (isolated port).
  - Runs Redis 7 Alpine on `127.0.0.1:6380`.
  - Runs Apache Kafka KRaft Broker (`confluentinc/cp-kafka:7.6.0`) on `127.0.0.1:9094`.
  - Runs `hyrrapp-gateway` on `127.0.0.1:8080`.
  - Runs microservices (`hyrrapp-notification-service:8082`, `hyrrapp-billing-service:8083`, `hyrrapp-core-backend:8081`).
* `Dockerfile`: Multi-stage Docker container build utilizing Eclipse Temurin 21 JDK for compile and JRE for minimal production runtime.
* `frontend/Dockerfile`: Alpine Nginx container hosting static assets and proxying `/api` to Gateway.
* `deploy/k8s/`: Kubernetes manifests for scalable cluster deployments.

---

## 8. Test Directories & Verification Inventory

* **Monolith Test Suite (`src/test/java`)**:
  - Contains **700 test source files** across all domain modules.
  - Search tests in `src/test/java/com/hyrrapp/modules/search`:
    - `JobDiscoverySearchAndFilterIntegrationTest.java` (15 KB)
    - `JobSearchControllerIntegrationTest.java` (5.5 KB)
    - `JobSearchServiceTest.java` (7.0 KB)
    - `ApplicationSearchControllerIntegrationTest.java` (9.8 KB)
    - `ApplicationSearchServiceTest.java` (10.0 KB)
    - `InterviewSearchControllerIntegrationTest.java` (7.3 KB)
    - `InterviewSearchServiceTest.java` (5.1 KB)
* **Search Microservice Test Suite (`services/hyrrapp-search-service/src/test/java`)**:
  - `architecture/SearchServiceArchitectureTest.java`: Verifies architectural integrity and safety invariants.
  - `engine/SearchRelevanceAndQueryUnitTest.java`: Unit tests for token relevance scoring and query builders.
  - `Module39SearchIntegrationTest.java`: End-to-end HTTP MockMvc integration test suite testing all endpoints, facets, and event deduplication.

