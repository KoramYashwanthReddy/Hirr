# API and Event Contract Acceptance Report

## 1. Scope of Contract Governance
Contract governance in HUSP ensures backward and forward compatibility across search APIs, client requests/responses, and Kafka CDC event schemas:
* DTO schemas in `com.hyrrapp.search.dto`.
* API controllers under `/api/v1/search/**`.
* Kafka event payloads and Avro/JSON schema versions.
* Backward compatibility validation suite (`SearchContractCompatibilityTest`).

## 2. API Contract Verification
1. **Search Request DTO (`SearchRequest`)**:
   * Accepts optional `query`, `entityTypes`, `filters`, `page`, `size`, `sortBy`, `sortOrder`.
   * Unspecified fields cleanly default to sensible values (`page=0`, `size=20`, `sortBy=_score`).
   * Bounded limits: `size <= 100`, `query.length() <= 500`.
2. **Search Response DTO (`SearchResponse`)**:
   * Standardized envelope: `totalHits`, `page`, `size`, `totalPages`, `results`, `facets`, `tookMs`.
   * Results format is consistent across all search domains (`Job`, `Candidate`, `Company`, `Document`).
3. **Error Response Format**:
   * Uses standardized `ApiResponse.error(String message, String errorCode)` format across all exceptions.

## 3. Event Contract Compatibility
* Kafka event payloads carry explicit `schemaVersion` fields.
* Minor version increments add optional fields without breaking older consumers.
* Consumers ignore unmapped properties via Jackson `@JsonIgnoreProperties(ignoreUnknown = true)`.

## 4. Contract Acceptance Verdict
* **Gate G-10 Status**: **PASS**
* API and event contracts are stable, fully backward-compatible, and guarded by automated contract tests.

