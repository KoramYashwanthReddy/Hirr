# Module 18 — API Architecture and Route

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 18 — Unified Search API and Request Validation  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Selected API Route & Justification

- **Primary Unified Structured Search Route:** `POST /api/v1/search`
- **Backward-Compatible Query Parameter Route:** `GET /api/v1/search` (preserved from earlier modules)
- **Controller:** `com.hyrrapp.search.controller.GlobalSearchController`

### Route Justification:
1. **Conforms to Module 05 Namespace:** Adheres to `/api/v1/search` versioning and resource conventions.
2. **Structured Criteria Support:** `POST /api/v1/search` accepts a typed JSON payload (`UnifiedSearchRequest`) supporting multi-entity selection (`entityTypes`) and typed filter arrays (`filters`) without exposing complex query criteria in URL query strings.
3. **Backward Compatibility:** Existing `GET /api/v1/search` and specialized GET endpoints (`/jobs`, `/companies`, `/candidates`, `/facets`, `/suggestions`, `/recent`) remain untouched and 100% compatible with existing callers.

---

## 2. Layered Execution Boundary Architecture

```mermaid
flowchart LR
    Client["Client / Gateway"] -->|POST /api/v1/search| Controller["GlobalSearchController"]
    Controller -->|Validate Input & Principal| Validator["UnifiedSearchRequestValidator"]
    Validator -->|Lookup Allowed Entities & Fields| Registry["SearchEntityRegistry"]
    Validator -->|ValidatedSearchCriteria| Port["UnifiedSearchExecutionPort"]
    Port -->|DefaultUnifiedSearchExecutionAdapter| Service["SearchService / SearchEngine"]
    Port -.->|Unimplemented Domain / Offline| Err503["HTTP 503 SEARCH_EXECUTION_UNAVAILABLE"]
```

- **Transport Layer (`GlobalSearchController`):** Handles HTTP deserialization and `@AuthenticationPrincipal SearchPrincipal` resolution.
- **Validation Layer (`UnifiedSearchRequestValidator`):** Enforces query bounds, DSL injection checks, `SearchEntityRegistry` entity/filter allowlists, role checks, and server-side tenant boundary validation, producing an immutable `ValidatedSearchCriteria`.
- **Execution Boundary (`UnifiedSearchExecutionPort` / `DefaultUnifiedSearchExecutionAdapter`):** Clean interface separating HTTP transport from query execution modules (Modules 19–24). Never fabricates results when execution is unavailable.

