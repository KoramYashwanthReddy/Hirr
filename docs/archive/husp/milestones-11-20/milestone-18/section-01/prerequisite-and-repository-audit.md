# Module 18 — Prerequisite and Repository Audit

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 18 — Unified Search API and Request Validation  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Repository Components Inspected

Before implementing Module 18, a full inspection of the repository was performed across Maven modules, application entry points, security configurations, exception handlers, and existing search packages:

1. **Maven Modules & Entry Points:**
   - `services/hyrrapp-common`: Shared contracts (`ApiResponse<T>`, `BadRequestException`, `ResourceNotFoundException`, correlation filters, HMAC signing).
   - `services/hyrrapp-jobs-service`: Authoritative job management and transactional outbox publisher.
   - `services/hyrrapp-search-service`: Search service (`SearchServiceApplication`), port `8088`, Java 21, Spring Boot 4.1.x.

2. **Relevant Packages & Classes Discovered in `hyrrapp-search-service`:**
   - `com.hyrrapp.search.controller.GlobalSearchController`: Exposes `GET /api/v1/search` and specialized GET endpoints (`/jobs`, `/companies`, `/candidates`, `/facets`, `/suggestions`, `/recent`).
   - `com.hyrrapp.search.config.SearchExceptionHandler`: Centralized `@RestControllerAdvice` translating exceptions to `ApiResponse<T>` with zero stack-trace leakage.
   - `com.hyrrapp.search.security.SearchSecurityConfiguration`: Stateless JWT filter chain (`SearchJwtAuthenticationFilter`) and internal service authentication (`InternalSearchAuthFilter`).
   - `com.hyrrapp.search.security.SearchPrincipal`: Server-side authenticated identity holding `id`, `email`, `role`, `companyId` (tenant ID), and authorities.
   - `com.hyrrapp.search.document.SearchEntityRegistry`: Thread-safe canonical registry defining `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, and `RECRUITMENT_CONTENT` along with their approved `searchableFields`, `filterableFields`, `sortableFields`, and `displayFields`.
   - `com.hyrrapp.search.service.SearchService` / `SearchServiceImpl`: Existing search execution service backed by `SearchEngine` (`LocalProjectionSearchEngine`).

---

## 2. Existing API & Security Conventions (Module 05 Evidence)

From `docs/husp/module-05/`:
- **URI Namespace:** Public search endpoints reside under `/api/v1/search`.
- **Response Envelope:** All endpoints return `ApiResponse<T>` (`success`, `code`, `message`, `data`, `timestamp`).
- **Validation Limits:**
  - Maximum query length: `200` characters.
  - Page index bounds: `0 <= page <= 500`.
  - Page size bounds: `1 <= size <= 50` (default `20`).
  - Salary range invariant: `0 <= salaryMin <= salaryMax`.
- **Authentication & Authorization:**
  - Public search (`JOB`, `COMPANY`) is permitted for both anonymous and authenticated users (`permitAll`), while candidate search (`CANDIDATE`) strictly requires `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, or `ROLE_INTERNAL_SERVICE`.
  - Tenant context (`companyId`) is resolved from `SearchPrincipal.getCompanyId()` for tenant-scoped operations; client-supplied tenant overrides are never trusted to escalate access.

---

## 3. Modules 01–17 Implementation & Documentation Evidence

- **Modules 01–05:** Architecture, infrastructure, and API standards certified.
- **Module 06:** `SearchDocumentEnvelope`, `SearchEntityType`, and `SearchEntityRegistry` implemented and tested.
- **Modules 07–10:** Domain mappers and eligibility rules for People/Candidates, Jobs, Companies, and Recruitment Documents implemented.
- **Module 11:** `CanonicalIndexRegistry` and `IndexFamily` (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`) implemented.
- **Module 12:** Historical backfill orchestrator and extractors implemented.
- **Modules 13–15:** Transactional outbox, Kafka topic governance, and idempotent ingestion workers implemented.
- **Module 16:** Index reconciliation, replay, and recovery implemented.
- **Module 17:** Search data validation and source-to-index consistency verified (354/354 workspace tests passing).

---

## 4. Verified Search Capabilities vs. Missing Prerequisites

- **Verified Capabilities:**
  - `JOB`, `COMPANY`, and `CANDIDATE` projections have active retrieval support via `SearchService` / `LocalProjectionSearchEngine`.
  - `DOCUMENT` and `RECRUITMENT_CONTENT` are registered in `SearchEntityRegistry` (Modules 06 & 10), with document projections and mappers implemented, while full multi-field OpenSearch retrieval for those domains is scheduled for Module 20.
- **Missing / Future Prerequisites (Not Blockers for Module 18):**
  - Full query normalization & text analysis pipeline (Module 19).
  - Full-text multi-field OpenSearch query engine (Module 20).
  - Centralized cross-role search authorization engine (Module 37).
  - Where a requested domain (such as `DOCUMENT` or `RECRUITMENT_CONTENT`) or an offline execution engine cannot execute retrieval yet, the Module 18 execution boundary must explicitly report `ENGINE_UNAVAILABLE` (HTTP `503 Service Unavailable` with error code `SEARCH_EXECUTION_UNAVAILABLE`) rather than fabricating results.

---

## 5. Proposed Files and Components for Module 18

1. **API Package (`com.hyrrapp.search.api`):**
   - `UnifiedSearchRequest.java`: Typed POST request contract (`query`, `entityTypes`, `filters`, `page`, `size`, `sort`, `tenantId`).
   - `SearchFilterCriterion.java`: Typed filter criterion (`field`, `operator`, `value`).
   - `SearchFilterOperator.java`: Approved filter operator allowlist (`EQ`, `IN`, `GTE`, `LTE`).
   - `UnifiedSearchResponse.java`: Typed response contract with `correlationId`, `query`, `requestedEntityTypes`, `executionStatus`, `totalCount`, `page`, `size`, `appliedFilters`, and `categories`.
   - `SearchExecutionStatus.java`: Execution status enum (`SUCCESS`, `ENGINE_UNAVAILABLE`).
   - `UnifiedSearchRequestValidator.java`: Strict server-side validator enforcing query constraints, DSL/injection guards, `SearchEntityRegistry` entity-type allowlist, per-entity filter field allowlist from `SearchEntityRegistry`, operator validation, pagination bounds, and tenant-context security checks.
   - `UnifiedSearchExecutionPort.java` & `DefaultUnifiedSearchExecutionAdapter.java`: Clean execution boundary delegating supported domains (`JOB`, `COMPANY`, `CANDIDATE`) with role/tenant enforcement, and raising `SearchExecutionUnavailableException` when an unimplemented domain retrieval or unavailable engine is invoked.
   - `SearchExecutionUnavailableException.java`: Dedicated exception translated to HTTP `503 Service Unavailable` (`SEARCH_EXECUTION_UNAVAILABLE`).
2. **Controller & Config Updates:**
   - `GlobalSearchController.java`: Add `POST /api/v1/search` endpoint while preserving `GET /api/v1/search` for backward compatibility.
   - `SearchSecurityConfiguration.java`: Permit `POST /api/v1/search` at the HTTP filter level (matching `GET /api/v1/search`) while enforcing role/tenant authorization for restricted entity types (`CANDIDATE`, `DOCUMENT`) inside the validator/execution boundary.
   - `SearchExceptionHandler.java`: Handle `SearchExecutionUnavailableException` (HTTP 503) and include correlation ID support.

---

## 6. Explicit Module 18 Scope Boundaries

- **In Scope:** `POST /api/v1/search` route, typed request/response DTOs, strict query/entity/filter/limit validation, DSL injection prevention, tenant-override rejection, role-gated entity access (`CANDIDATE` / `DOCUMENT`), clean execution boundary with honest `503 SEARCH_EXECUTION_UNAVAILABLE` behavior when retrieval is not available, unit and MockMvc integration tests, and 10 documentation reports.
- **Out of Scope:** Module 19 (Query Normalization), Module 20 (Full-Text Retrieval Engine), Module 21 (Synonyms/Typo Recovery), Module 22 (Advanced Faceting/Pagination Engine), Module 23 (Result Blending), Module 24 (Query Optimization).

