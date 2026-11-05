# HUSP Module 53 — API Compatibility Policy

## 1. Architectural Versioning Convention

HUSP adheres to **URI-based major versioning combined with additive backward-compatible evolution**:
- All search REST endpoints are rooted at `/api/v1/search/**`.
- Major breaking changes that cannot be accommodated through additive evolution require a new path prefix (e.g., `/api/v2/search`).
- Within a major version (e.g. `v1`), all contract changes must be strictly backward compatible.
- The default API version is `v1`. Both request DTOs (`UnifiedSearchRequest`) and response envelopes (`UnifiedSearchResponse`) include an optional `apiVersion` attribute defaulting to `"v1"`.

---

## 2. Change Classification Rules

```
                      +---------------------------------------+
                      | Proposed API Contract Change Request |
                      +---------------------------------------+
                                          |
                +-------------------------+-------------------------+
                |                                                   |
                v                                                   v
    [ Non-Breaking Changes ]                              [ Breaking Changes ]
    - Adding optional request fields                     - Removing or renaming fields
    - Adding optional response fields                    - Mutating data types or formats
    - Relaxing validation constraints                    - Making optional fields mandatory
    - Adding new endpoints                               - Altering sorting/pagination math
    - Adding optional query parameters                   - Altering security/tenant rules
                |                                                   |
                v                                                   v
     Allowed within /api/v1/search                       Requires /api/v2/search or
                                                         Formal Deprecation Process
```

### Non-Breaking Changes (Permitted in `v1`)
1. **Adding Optional Request Fields**: New fields must have safe defaults (e.g., `apiVersion = "v1"`).
2. **Adding Response Fields**: Because the frontend and internal clients operate with `FAIL_ON_UNKNOWN_PROPERTIES = false`, new response properties do not cause client deserialization errors.
3. **Adding New Filter Keys / Facets**: Must be registered in `SearchFilterFieldRegistry` and `SearchFacetRegistry`.
4. **Adding New Search Endpoints**: Independent endpoints (e.g., `/api/v1/search/admin/contracts/inventory`) expand capabilities without altering existing contracts.

### Breaking Changes (Prohibited in `v1` without Deprecation)
1. **Removing or Renaming Fields**: Any client expecting the previous field will fail or receive null.
2. **Changing Data Types**: e.g., changing `salaryMin` from integer to a complex object `{ amount, currency }`.
3. **Tightening Validation Rules**: e.g., decreasing `MAX_QUERY_LENGTH` below 200 or making `facets` mandatory.
4. **Changing Error Formats**: Clients rely on `ApiResponse<T>` with standard codes (`VALIDATION_ERROR`, `BAD_REQUEST`, `ACCESS_DENIED`).
5. **Altering Authorization & Tenant Isolation**: Server-side tenant isolation cannot be weakened or delegated to client request bodies.

---

## 3. Client Resilience Guarantees

- **Tolerant Reader Pattern**: Clients are expected to ignore unrecognized properties in response JSON.
- **Stable Error Envelopes**: All exceptions map through `SearchExceptionHandler` to `ApiResponse<Void>` or `ApiResponse<Map<String, String>>`. Stack traces and internal server details are never exposed.
- **Safe Pagination Contracts**: Page numbers are 0-indexed; page sizes are clamped between 1 and 50 (default 20); total results are bounded by `MAX_RESULT_WINDOW = 10,000`.

