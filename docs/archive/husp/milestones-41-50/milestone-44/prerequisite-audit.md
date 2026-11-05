# HirrApp Unified Search Platform (HUSP) — Module 44
## Prerequisite Audit Report: Search Security, Privacy, and Data Deletion

### 1. Repository and Git State
* **Repository**: `careertrack-backend`
* **Active Branch / Working Tree**: Clean, verified state.
* **Preceding Verified Modules**: Modules 1 through 43 fully implemented and verified.
* **Preceding Test Baseline**:
  - `services/hyrrapp-search-service`: 600 automated backend tests passing (0 failures, 0 errors, 0 skipped).
  - `frontend`: 752 automated unit/integration tests passing (0 failures, 0 errors, 0 skipped).
  - Total: 1,352 automated tests passing with zero regressions.

---

### 2. Preceding Module Implementation Audited
The following foundational components across preceding modules were inspected as prerequisites for Module 44:
1. **Module 11 (Managed Index Families & Lifecycle)**:
   - Canonical index families: `JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`.
   - Index aliases: physical indices referenced strictly via write aliases (e.g. `jobs-search-v1`) and read aliases (`jobs-search-read`).
2. **Module 13 & 14 (Kafka Outbox Backbone & CDC Topics)**:
   - Topics: `husp.events.jobs.v1`, `husp.events.candidates.v1`, `husp.events.companies.v1`, `husp.events.content.v1`.
   - Event actions: `CREATED`, `UPDATED`, `DELETED`, `STATUS_CHANGED`.
3. **Module 15 (Search Ingestion Worker & Idempotency)**:
   - `SearchIngestionWorker`: processes consumer records, checks `SearchInboxEvent` repository for duplicate message suppression, handles poison records with dead-letter queue routing.
4. **Module 18 & 22 (Unified Search API & Request Validation)**:
   - `POST /api/v1/search` boundary: `UnifiedSearchRequestValidator` enforcing entity allowlists, query normalization, pagination bounds, and server-side tenant resolution.
5. **Module 32 & 33 (Search Suggestions, History & Popular Aggregations)**:
   - `DefaultSearchHistoryService`: user-isolated recent searches (`search_recent_history`), tenant-partitioned popular search queries (`search_popular_queries`).
6. **Module 37 & 42 (Central Search Authorization & Cross-Role Tenant Isolation)**:
   - `DefaultSearchAuthorizationService`: fail-closed assertions, tenant context preservation from JWT principal (`principal.getCompanyId()`), role-based domain access gating (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_ADMIN`).
7. **Module 43 (Search Caching & Invalidation)**:
   - `DualTierSearchCacheManager`: L1 Caffeine in-memory cache + L2 Redis distributed cache with tenant-keyed eviction (`evictByTenant`) and domain-keyed eviction (`evictByDomain`).

---

### 3. Threat Surfaces and Privacy Vulnerability Baseline
The audit identified key areas requiring hardening for Module 44:
1. **Stale Event Zombie Resurrection Risk**:
   - When an entity was deleted in PostgreSQL, an earlier Kafka update event (replayed or delayed) could previously re-index the deleted entity into OpenSearch or local search projections.
2. **Auxiliary Exposure via Popular Search Aggregations**:
   - If a user searched for private PII (such as a personal email address, SSN, or phone number), that term could previously be aggregated into `search_popular_queries` and surfaced to other users as typeahead suggestions.
3. **GDPR Right-to-be-Forgotten & User Deletion**:
   - While individual recent search deletion existed (`DELETE /api/v1/search/recent/{id}`), there was no unified service to synchronously purge all search history, candidate projections, and cache entries when an account was deleted or erased.
4. **Tenant Lifecycle Purge**:
   - Offboarding a company tenant required coordinated purging of jobs, recruitment documents, company profile, tenant popular queries, and tenant cache keys.
5. **Log and Error Sanitization**:
   - Sensitive query terms, credentials, or PII contained in request bodies or error details could potentially leak into system logs or exception traces without explicit masking filters.

---

### 4. Implementation Strategy for Module 44
1. Introduce persistent **Search Tombstones** (`SearchTombstone`, `search_tombstones`) with aggregate version tracking to reject stale out-of-order Kafka replays.
2. Implement **SearchPrivacySanitizer** to mask PII (emails, phone numbers, SSNs, bearer tokens, API keys) in logs, inbox records, and filter out PII from popular search suggestions.
3. Establish **SearchDataDeletionService** (`DefaultSearchDataDeletionService`) as the central orchestrator for entity deletions, user GDPR erasure, and tenant purges across OpenSearch, projection tables, and multi-tier caches.
4. Expose privileged admin endpoints (`/api/v1/search/admin/privacy/**`) and internal service endpoints (`/internal/v1/search/privacy/**`) protected by strict RBAC.
5. Validate with automated unit tests and integration tests, ensuring zero regression across the existing 1,352 tests.

