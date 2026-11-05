# Module 57 — Configuration Validation and Defaults

## 1. Validation Rules Engine
Every mutation proposed via `UpdateSearchConfigRequest` is evaluated by `SearchConfigurationGovernanceService.validateConfiguration(...)` prior to activation:

1. **Pagination Limits**:
   - `defaultPageSize`: Must be an integer between 1 and 50.
   - `maxPageSize`: Must be an integer between 10 and 100.
   - **Cross-Field Invariant**: `defaultPageSize <= maxPageSize`. (Rejects configurations where default exceeds max).
2. **Query Execution Limits**:
   - `maxQueryLength`: Must be an integer between 20 and 500 characters.
3. **Capacity & Reliability Bounds**:
   - `maxConcurrentSearches`: Must be between 5 and 500 permits.
   - `searchTimeoutMs`: Must be between 100 ms and 30,000 ms.
   - `maxRetryAttempts`: Must be between 0 and 5 attempts.
4. **Relevance Weights**:
   - Must be finite floating-point numbers (`Double.isFinite(w)`).
   - Must lie within the bounded range $[0.0, 10.0]$. (Negative numbers, `NaN`, and `Infinity` are rejected).
5. **Security Sanitization**:
   - Rejects any configuration keys containing SQL/script injection payloads or raw OpenSearch script blocks.

---

## 2. Default Values & Baseline Consistency
If an optional property is omitted from an update request, the system retains the existing valid value from the active snapshot, preventing accidental deletion of operational defaults.

