# Module 18 — Error Response Contract

## 1. Standardized Error Envelope (`ErrorResponse`)
`SearchExceptionHandler` (annotated with `@RestControllerAdvice(basePackages = "com.hyrrapp.search")`) returns the canonical `com.hyrrapp.dto.ErrorResponse` across all HUSP search endpoints and attaches `X-Correlation-ID` to the HTTP response headers.

```json
{
  "timestamp": "2026-11-01T23:05:00",
  "status": 400,
  "error": "Bad Request",
  "errorCode": "VALIDATION_ERROR",
  "message": "Invalid search request parameters",
  "path": "/api/v1/search",
  "correlationId": "req-m18-trace-001",
  "details": {
    "query": "Search query must not be blank",
    "size": "Page size must not exceed 50"
  }
}
```

## 2. HTTP Status and Error Code Mapping

| Scenario | Exception Class | HTTP Status | `errorCode` | Safe Client Message |
| :--- | :--- | :--- | :--- | :--- |
| Invalid query, unknown fields, disallowed filter/sort/entityType, invalid pagination | `SearchRequestValidationException` | `400 Bad Request` | `VALIDATION_ERROR` | `"Invalid search request parameters"` + field-level `details` map |
| Malformed JSON body or unreadable enum value | `HttpMessageNotReadableException` | `400 Bad Request` | `MALFORMED_REQUEST_BODY` | `"Malformed JSON request body or invalid field format"` |
| Missing/invalid parameter on `GET /api/v1/search` | `IllegalArgumentException` / `MethodArgumentTypeMismatchException` | `400 Bad Request` | `VALIDATION_ERROR` | Safe parameter diagnostic |
| Restricted entity type (`candidate`, `document`) requested without recruiter/admin role, or client `tenantId` spoofing attempt | `AccessDeniedException` | `403 Forbidden` | `ACCESS_DENIED` | `"Access denied to requested search resource"` |
| Requested entity type (`document`, `content`) retrieval not yet wired (pending Module 20) or search backend unavailable | `SearchExecutionUnavailableException` | `503 Service Unavailable` | `SEARCH_EXECUTION_UNAVAILABLE` | `"Search execution is currently unavailable for the requested criteria"` |
| Unhandled internal exception | `Exception` | `500 Internal Server Error` | `INTERNAL_SERVER_ERROR` | `"An unexpected error occurred"` (stack traces and index names never leaked) |

