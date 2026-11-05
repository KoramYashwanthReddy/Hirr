# HirrApp Unified Search Platform (HUSP) — Module 43
## Prerequisite Audit Report: Search Caching and Cache Invalidation

### 1. Repository and Git State
* **Repository**: `careertrack-backend`
* **Active Branch / Working Tree**: Clean, verified state.
* **Preceding Verified Modules**: Modules 1 through 42 fully implemented and audited.
* **Preceding Test Baseline**:
  - `services/hyrrapp-search-service`: 582 tests passing (0 failures, 0 errors, 0 skipped).
  - `frontend`: 752 tests passing (0 failures, 0 errors, 0 skipped).
  - Total: 1,334 automated tests passing with zero regressions.

---

### 2. Previous Module Reports Inspected
The following canonical module documentation and implementation artifacts were audited:
* **Module 1**: Repository Audit and Architecture Discovery — Spring Boot, Maven multi-module architecture, PostgreSQL authoritative data source.
* **Module 3 & 4**: Search Infrastructure & Environment Validation — OpenSearch as derived search index, Redis container configuration in `docker-compose.microservices.yml`.
* **Module 5**: Search API Standards & Conventions — Canonical REST structure (`/api/v1/search/**`), envelope formats (`ApiResponse<T>`).
* **Module 11**: Multi-Tenant Search Index Design & Lifecycle — Managed index families (`JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`), write aliases, and read aliases.
* **Module 13 & 14**: Transactional Outbox & Kafka Event Backbone — Event-driven change data capture for job, company, profile, and document mutations.
* **Module 15**: Search Ingestion Workers & Idempotent Indexing — `SearchIngestionWorker` processing Kafka records, index synchronization, and status checks.
* **Module 18**: Unified Search API & Request Validation — `POST /api/v1/search`, `UnifiedSearchRequestValidator`, entity allowlists, and filter normalization.
* **Module 22 & 23**: Pagination, Sorting, Faceted Filtering & Cross-Domain Orchestration — Query planning, execution adapter, and result blending.
* **Module 30**: Search Ranking Configuration & Feature Management — Governance-controlled ranking policies and in-memory policy cache.
* **Module 32 & 33**: Search Autocomplete, History & Popular Searches — Prefix typeahead in `SearchAutocompleteEngine`, user-partitioned recent searches in `DefaultSearchHistoryService`.
* **Module 37 & 42**: Centralized Search Authorization & Cross-Role Tenant Isolation — Three-tier defense-in-depth, `DefaultSearchAuthorizationService`, fail-closed domain assertions, PII sanitization.

---

### 3. Existing Cache Technologies and Configuration

#### 3.1 Dependencies & Infrastructure
* Root `pom.xml` provides `spring-boot-starter-data-redis` and `spring-boot-starter-cache` in dependency management.
* `services/hyrrapp-search-service/pom.xml` has incorporated `spring-boot-starter-data-redis` and `spring-boot-starter-cache`.
* `docker-compose.microservices.yml` provisions `redis-services` (`redis:7-alpine`) on port 6379 (forwarded to 6380) with 256MB max memory.

#### 3.2 Existing In-Memory Caching Implementations
Prior to Module 43, caching existed only as fragmented, isolated in-memory maps:
1. `SearchAutocompleteEngine`:
   - Uses an internal `ConcurrentHashMap<String, CacheEntry>` with TTL expiration (default 60s).
   - Key: `normQuery|domainFilter|effectiveTenantId|candidateAccess`.
   - Disabled by default (`cache-enabled: false`). Lacked centralized invalidation hooks.
2. `DefaultSearchHistoryService`:
   - Uses an internal `ConcurrentHashMap<String, CacheEntry>` for popular queries and suggestions (default 60s TTL).
   - Disabled by default (`cache-enabled: false`).
3. `SearchRankingConfigurationServiceImpl`:
   - Uses an `AtomicReference<SearchRankingConfiguration>` refreshed dynamically via governance reload.

---

### 4. Inventory of Cacheable Search Operations

| Search Operation | Endpoint / Component | Read Volume | Sensitivity | Authorization Tier | Invalidation Signal | Cache Decision |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: |
| **Public Unified Search** | `POST /api/v1/search` (`JOB`, `COMPANY`) | High | Low | Public | Job/Company CDC event | **CACHEABLE** (L1/L2) |
| **Tenant Document Search** | `POST /api/v1/search` (`DOCUMENT`) | Low-Med | High | Privileged Tenant | Document CDC event | **RESTRICTED CACHE** (Tenant-isolated) |
| **Candidate Talent Search** | `POST /api/v1/search` (`CANDIDATE`) | Med | High | Privileged Recruiter | Candidate profile CDC | **RESTRICTED CACHE** (Role-scoped) |
| **Public Autocomplete** | `GET /api/v1/search/autocomplete` | Very High | Low | Public | Batch index refresh | **CACHEABLE** (L1/L2 short TTL) |
| **Global Facets** | `GET /api/v1/search/facets` | High | Low | Public | Index update | **CACHEABLE** (L1/L2) |
| **Tenant Facets** | `GET /api/v1/search/facets?companyId=XYZ` | Medium | Medium | Tenant Member | Organization CDC event | **CACHEABLE** (Tenant-isolated) |
| **Popular Queries** | `GET /api/v1/search/popular` | High | Low | Public | Periodic aggregation | **CACHEABLE** (L1/L2) |
| **User Search History** | `GET /api/v1/search/recent` | Med | High | User-isolated | User search / clear | **NO CACHE / LOCAL ONLY** |

---

### 5. Tenant and Authorization Requirements
1. **Pre-Read Authorization**: Authorization must be verified *before* inspecting or returning cached results. A cache hit must never bypass `SearchAuthorizationService.assertDomainAccess` or `resolveEffectiveTenantId`.
2. **Tenant-Partitioned Keys**: All cached entries containing tenant-sensitive data (e.g. documents, company-specific facets, recruiter talent searches) must encode the authenticated `companyId` in the cache key.
3. **Role-Tiered Keys**: Cache keys must distinguish authorization tiers (`PUBLIC`, `RECRUITER`, `ADMIN`) so that public users cannot retrieve cached talent searches or internal document metadata.
4. **Post-Deserialization Validation**: Deserialized cached responses are inspected before returning to verify that the entry's target tenant and authorization scope match the current caller's credentials.

---

### 6. Data-Change and Invalidation Mechanisms
* In HUSP, search documents are derived from upstream domain services via Kafka events consumed by `SearchIngestionWorker`:
  - `JOB` events: `JOB_CREATED`, `JOB_UPDATED`, `JOB_DELETED`, `JOB_STATUS_CHANGED`.
  - `COMPANY` events: `COMPANY_UPDATED`, `COMPANY_VERIFIED`.
  - `CANDIDATE` events: `PROFILE_UPDATED`, `PROFILE_VISIBILITY_CHANGED`.
  - `DOCUMENT` events: `DOCUMENT_UPLOADED`, `DOCUMENT_DELETED`.
* **Invalidation Hook**: When `SearchIngestionWorker` indexes, deletes, or purges a search document in OpenSearch, it dispatches an invalidation signal to `SearchCacheManager`, purging affected domain and tenant cache entries.
* **Governance Updates**: When governance policies or ranking configurations change, `SearchPlatformAdminController` triggers a cache eviction.

---

### 7. Existing Defects, Risks, and Technical Debt
1. **Risk of Cache Poisoning / Overwrite**: Unauthenticated callers supplying fake `tenantId` parameters could attempt to poison or inspect tenant caches. Remediation: Centralized validator rejects unauthenticated tenant parameters with HTTP 403 before cache lookup.
2. **Redis Outage / Unavailability**: If Redis is offline, the search service must not fail or throw unhandled exceptions. Remediation: Implement dual-tier cache with safe in-memory fallback (L1) and bounded cache-aside fallback to primary search execution.
3. **Serialization Fragility**: Schema changes or polymorphic deserialization issues could crash worker threads. Remediation: Use structured cache envelopes with strict JSON serialization and fail-safe deserialization handlers.

---

### 8. Proposed Module 43 Implementation Plan
1. **Cache Core Components**:
   - `SearchCacheProperties`: Externalized configuration (`redis-enabled`, `default-ttl-seconds`, `max-l1-entries`, `key-prefix`).
   - `SearchCacheKeyBuilder`: Deterministic, collision-resistant key generator encoding operation, domain, tenant ID, authorization tier, normalized query, and filter hash.
   - `SearchCacheEnvelope<T>`: Safe serialization wrapper with versioning and security metadata.
   - `SearchCacheService` & `DualTierSearchCacheManager`: L1 (in-memory) + L2 (Redis via `RedisTemplate<String, byte[]>`) with graceful degradation.
2. **Integration into Search Pipelines**:
   - Integrate caching into `UnifiedSearchExecutionPort` / `DefaultUnifiedSearchExecutionAdapter`.
   - Integrate caching into `GlobalSearchController` for facet retrieval.
   - Connect invalidation signals into `SearchIngestionWorker` for real-time cache eviction upon document mutation.
3. **Verification**:
   - Unit tests for key generation, collision prevention, and serialization resilience.
   - Multi-tenant cache isolation tests.
   - Redis outage / failure resilience tests.
   - Full regression suite execution.

