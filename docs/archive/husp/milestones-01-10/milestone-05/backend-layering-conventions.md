# MODULE 05: BACKEND LAYERING AND ARCHITECTURAL CONVENTIONS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Architectural Layering Model

All backend search components must respect strict directional layering:

```mermaid
flowchart TD
    CTRL[Controller Layer: GlobalSearchController, InternalSearchController]
    SRV[Service Orchestration: SearchService, SearchIndexingService]
    ENG[Engine Layer: SearchEngine SPI]
    ADAPT[Adapters: OpenSearchClient, LocalProjectionSearchEngine]
    REPO[Repository Layer: JPA Projections, Redis Cache, Kafka Outbox]

    CTRL --> SRV
    SRV --> ENG
    ENG --> ADAPT
    ADAPT --> REPO
```

---

## 2. Layer Responsibilities & Strict Boundaries

### A. Controller Layer (`com.hyrrapp.search.controller`)
- **Allowed**: Parameter extraction, input validation annotations, `@AuthenticationPrincipal` injection, HTTP response wrapping via `ResponseEntity<ApiResponse<T>>`.
- **Forbidden**: Direct calls to OpenSearch, SQL queries, transactional manipulation, entity persistence.

### B. Service Layer (`com.hyrrapp.search.service`)
- **Allowed**: Search domain coordination, user search history recording, query sanitization, business validation, metric recording.
- **Forbidden**: HTTP request/response object handling (e.g. `HttpServletRequest`, `HttpServletResponse`).

### C. Search Engine Layer (`com.hyrrapp.search.engine`)
- **Interface**: `SearchEngine.java` defines domain search contracts (`searchJobs`, `searchCompanies`, `searchCandidates`, `getFacets`, `getSuggestions`).
- **Implementations**:
  - `LocalProjectionSearchEngine`: In-memory and JPA projection fallback.
  - `OpenSearchEngine`: Production OpenSearch distributed query engine (Module 20+).

### D. Model & Projection Layer (`com.hyrrapp.search.model`)
- Denormalized search projections (`JobSearchProjection`, `CandidateSearchProjection`, `CompanySearchProjection`).
- **Forbidden**: Direct JPA cross-service entity joins (`@ManyToOne`, `@OneToMany`) to foreign tables outside the search schema.

