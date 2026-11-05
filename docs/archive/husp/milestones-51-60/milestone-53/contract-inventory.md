# HUSP Module 53 — Contract Inventory

## 1. Search API Contract Inventory

| HTTP Method & Path | API Version | Purpose | Request DTO | Response DTO | Auth Requirements | Tenant Boundary Enforcement | Classification |
| :--- | :---: | :--- | :--- | :--- | :--- | :--- | :---: |
| `POST /api/v1/search` | `v1` | Unified multi-domain search & ranking | `UnifiedSearchRequest` | `UnifiedSearchResponse` | Public or Authenticated | `SearchPrincipal.companyId` | **Implemented & Verified** |
| `GET /api/v1/search` | `v1` | Global search via query params | Query parameters | `GlobalSearchResponse` | Public or Authenticated | `SearchPrincipal.companyId` | **Implemented & Verified** |
| `GET /api/v1/search/jobs` | `v1` | Public job requisition search | Query parameters | `CategoryResultDto` | Public | Open / Global | **Implemented & Verified** |
| `GET /api/v1/search/companies` | `v1` | Public employer profile search | Query parameters | `CategoryResultDto` | Public | Open / Global | **Implemented & Verified** |
| `GET /api/v1/search/candidates` | `v1` | Talent search across candidates | Query parameters | `CategoryResultDto` | `ROLE_RECRUITER_OR_ADMIN` | `SearchPrincipal.companyId` | **Implemented & Verified** |
| `GET /api/v1/search/autocomplete` | `v1` | Real-time typeahead entity suggestions | Query parameters | `AutocompleteResponse` | Public or Authenticated | `SearchPrincipal.companyId` | **Implemented & Verified** |
| `GET /api/v1/search/query-suggestions` | `v1` | Blended recent & popular queries | Query parameters | `QuerySuggestionsResponse` | Public or Authenticated | `SearchPrincipal.companyId` | **Implemented & Verified** |
| `GET /api/v1/search/popular` | `v1` | Trending aggregated queries | Query parameters | `List<PopularSearchDto>` | Public or Authenticated | Global Aggregated | **Implemented & Verified** |
| `GET /api/v1/search/recent` | `v1` | Personal search history | Query parameters | `List<RecentSearchDto>` | Authenticated User | `SearchPrincipal.id` | **Implemented & Verified** |
| `POST /api/v1/search/recent` | `v1` | Record search submission | `RecentSearchRequest` | `RecentSearchDto` | Authenticated User | `SearchPrincipal.id` | **Implemented & Verified** |
| `DELETE /api/v1/search/recent/{id}` | `v1` | Delete single search history item | Path variable | Empty `ApiResponse` | Authenticated User | `SearchPrincipal.id` | **Implemented & Verified** |
| `DELETE /api/v1/search/recent` | `v1` | Clear personal search history | None | Empty `ApiResponse` | Authenticated User | `SearchPrincipal.id` | **Implemented & Verified** |
| `GET /api/v1/search/facets` | `v1` | Dynamic facet aggregation counts | Query parameters | `FacetResponse` | Public or Authenticated | `SearchPrincipal.companyId` | **Implemented & Verified** |
| `GET /api/v1/search/admin/contracts/inventory` | `v1` | Discover API & Event contract metadata | None | `SearchContractInventory` | `ROLE_ADMIN` / `ROLE_SUPERADMIN` | Administrative Platform | **Implemented & Verified** |
| `POST /api/v1/search/admin/contracts/evaluate-change` | `v1` | Classify breaking vs compatible changes | `EvaluateContractChangeRequest` | `SearchContractCompatibilityLevel` | `ROLE_ADMIN` / `ROLE_SUPERADMIN` | Administrative Platform | **Implemented & Verified** |

---

## 2. Event Contract Inventory (Kafka Event Backbone)

| Event Topic | DLT Topic | Aggregate Type | Supported Schema Versions | Required Headers | Required Payload Fields | Idempotency Key | Classification |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- | :---: |
| `husp.events.jobs.v1` | `husp.events.jobs.v1.dlt` | `JOB_POSTING` | 1, 2 | `X-Event-ID`, `X-Tenant-ID`, `X-Aggregate-Type`, `X-Aggregate-ID` | `eventId`, `tenantId`, `aggregateType`, `aggregateId`, `action` | `eventId` | **Implemented & Verified** |
| `husp.events.candidates.v1` | `husp.events.candidates.v1.dlt` | `CANDIDATE` | 1, 2 | `X-Event-ID`, `X-Tenant-ID`, `X-Aggregate-Type`, `X-Aggregate-ID` | `eventId`, `tenantId`, `aggregateType`, `aggregateId`, `action` | `eventId` | **Implemented & Verified** |
| `husp.events.companies.v1` | `husp.events.companies.v1.dlt` | `COMPANY` | 1, 2 | `X-Event-ID`, `X-Tenant-ID`, `X-Aggregate-Type`, `X-Aggregate-ID` | `eventId`, `tenantId`, `aggregateType`, `aggregateId`, `action` | `eventId` | **Implemented & Verified** |
| `husp.events.content.v1` | `husp.events.content.v1.dlt` | `RECRUITMENT_CONTENT` | 1, 2 | `X-Event-ID`, `X-Tenant-ID`, `X-Aggregate-Type`, `X-Aggregate-ID` | `eventId`, `tenantId`, `aggregateType`, `aggregateId`, `action` | `eventId` | **Implemented & Verified** |

---

## 3. Discovered Consumers & Compatibility Dependencies

1. **Frontend Search Client (`frontend/app/user/search/search.api.js`)**:
   - Consumes `POST /api/v1/search`, `GET /api/v1/search`, `/autocomplete`, `/query-suggestions`, `/recent`, `/popular`, `/facets`.
   - Expects standard `ApiResponse<T>` envelope containing `success`, `message`, `data`, and optional `correlationId`.
2. **Topbar Global Search Clients (`frontend/app/recruiter/layout/topbar/topbar.api.js` & `interviewer`)**:
   - Consumes `GET /api/v1/search/autocomplete` for fast header typeahead.
3. **Internal Event Consumers (`SearchIngestionKafkaListener`)**:
   - Consumes all 4 domain topics. Expects consistent header metadata and JSON payload envelopes.

