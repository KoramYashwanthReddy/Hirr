# HUSP Module 53 — Error Contract Compatibility Review

## 1. Unified Error Response Envelope

All search REST endpoints map exceptions to a standardized, machine-readable envelope using `ApiResponse<T>`:

```json
{
  "success": false,
  "code": "ERROR_CODE",
  "message": "Human readable explanation without sensitive details",
  "data": { ... optional field error map ... },
  "correlationId": "corr-uuid-1234"
}
```

---

## 2. Standardized Error Code Taxonomy

| Exception Type | HTTP Status | Error Code | Example Trigger | Leaks Internal Details? |
| :--- | :---: | :--- | :--- | :---: |
| `SearchRequestValidationException` | `400 Bad Request` | `VALIDATION_ERROR` | Query exceeds 200 chars or invalid sort key | **No** (Field error map returned) |
| `IllegalArgumentException` | `400 Bad Request` | `INVALID_PARAMETER` | Parameter type or range violation | **No** |
| `ResourceNotFoundException` | `404 Not Found` | `RESOURCE_NOT_FOUND` | Search history item not found | **No** |
| `AccessDeniedException` | `403 Forbidden` | `ACCESS_DENIED` | Candidate search attempted by non-recruiter | **No** |
| `SearchExecutionUnavailableException` | `503 Service Unavailable`| `SEARCH_EXECUTION_UNAVAILABLE`| OpenSearch cluster offline & degraded mode off | **No** |
| `MethodArgumentNotValidException` | `400 Bad Request` | `VALIDATION_ERROR` | Bean validation violations | **No** |
| `HttpMessageNotReadableException` | `400 Bad Request` | `MALFORMED_JSON` | Syntax error in JSON payload | **No** |
| `HttpRequestMethodNotSupportedException`| `405 Method Not Allowed` | `METHOD_NOT_ALLOWED` | `PUT` called on search endpoint | **No** |
| `Exception` (Generic Fallback) | `500 Internal Error` | `INTERNAL_SERVER_ERROR` | Unhandled runtime exception | **No** (Generic safe message) |

---

## 3. Error Contract Invariants

1. **Zero Stack Trace Exposure**: Stack traces are logged to internal log appenders with correlation IDs, but are **never returned to the HTTP caller**.
2. **Deterministic Empty Results vs. Errors**:
   - Zero search matches return HTTP 200 with `totalCount: 0`, `blendedResults: []`, and `executionStatus: "SUCCESS"`.
   - Engine failures return HTTP 503 or `partialResults: true` with `executionStatus: "PARTIAL_SUCCESS"`.
3. **Correlation ID Linkage**: The `correlationId` header (`X-Correlation-ID`) is mirrored in the error envelope, enabling tracing across distributed logs without leaking PII.

