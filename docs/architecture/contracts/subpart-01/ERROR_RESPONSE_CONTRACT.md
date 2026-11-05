# Standard Error Response Contract
## Unified RFC 9457-Compatible API Error Specification & Exception Mapping Standards

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-ERROR  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Unified Error Contract Specification

To maintain backward compatibility with the existing vanilla JavaScript frontend while standardizing on enterprise microservice practices, all error responses adhere to the schema implemented in [ErrorResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/api/ErrorResponse.java) and [services/hyrrapp-common](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/api/ErrorResponse.java):

```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Validation failed for candidate job application submission",
  "path": "/api/jobs/102/apply",
  "fieldErrors": {
    "yearsExperience": "Must be greater than or equal to 0",
    "workAuth": "Field 'workAuth' is required for this requisition"
  },
  "correlationId": "corr-c72b819f-7a2e-4e92-bc10-123456789abc",
  "requestId": "req-901284",
  "timestamp": "2026-10-24T12:00:00"
}
```

---

## 2. Standardized Field Semantics

| Field Name | Type | Presence | Description |
|---|---|---|---|
| `success` | `Boolean` | Mandatory | Always `false` on HTTP 4xx and 5xx errors. |
| `status` | `Integer` | Mandatory | The standard HTTP status code (e.g., `400`, `401`, `404`, `500`). |
| `error` | `String` | Mandatory | Standard HTTP reason phrase (e.g., `"Bad Request"`, `"Forbidden"`). |
| `code` | `String` | Mandatory | Machine-readable application error code from `ErrorCode` enum. |
| `message` | `String` | Mandatory | Human-readable explanation suitable for user display or debugging. |
| `path` | `String` | Mandatory | The request URI path where the error occurred. |
| `fieldErrors` | `Map<String, String>` | Optional | Key-value dictionary of invalid fields and error messages (validation errors). |
| `correlationId`| `String` | Mandatory | W3C distributed trace / correlation ID for log cross-referencing. |
| `requestId` | `String` | Optional | Unique HTTP request ID assigned by `hyrrapp-gateway`. |
| `timestamp` | `ISO-8601` | Mandatory | Server time when the error response was generated. |

---

## 3. Exception to HTTP Status Code Mapping Matrix

| Domain Scenario | HTTP Status Code | Canonical `code` (`ErrorCode`) | Example Message |
|---|---|---|---|
| Request Body Validation Failure | `400 Bad Request` | `VALIDATION_ERROR` | `"Form validation failed: [yearsExperience must be numeric]"` |
| Malformed JSON / Invalid Parameter | `400 Bad Request` | `INVALID_REQUEST` | `"Required request body is missing or unparseable"` |
| Unauthenticated / Missing Bearer Token | `401 Unauthorized` | `UNAUTHORIZED` | `"Authentication is required to access this resource"` |
| Expired JWT Token | `401 Unauthorized` | `TOKEN_EXPIRED` | `"Access token has expired. Please refresh credentials"` |
| Insufficient Role Privileges | `403 Forbidden` | `ACCESS_DENIED` | `"Access denied: Recruiter role required for this action"` |
| Cross-Tenant Access Violation | `403 Forbidden` | `TENANT_MISMATCH` | `"Access denied: You do not belong to company 402"` |
| Resource Not Found | `404 Not Found` | `RESOURCE_NOT_FOUND` | `"JobPosting with ID 1099 not found"` |
| Duplicate Submission / Unique Constraint | `409 Conflict` | `DUPLICATE_RESOURCE` | `"You have already submitted an active application for this job"` |
| Concurrent Update / Optimistic Locking | `409 Conflict` | `OPTIMISTIC_LOCK_CONFLICT` | `"The record was modified by another transaction. Please retry"` |
| Rate Limit Exceeded | `429 Too Many Requests`| `RATE_LIMIT_EXCEEDED` | `"Rate limit exceeded: 60 requests per minute permitted"` |
| Circuit Breaker Open / Remote Timeout | `503 Service Unavailable`| `SERVICE_UNAVAILABLE` | `"Job Service is temporarily unavailable. Please retry shortly"` |
| Unhandled Server Exception | `500 Internal Server Error`| `INTERNAL_ERROR` | `"An unexpected error occurred. Reference trace: corr-c72b..."` |

---

## 4. Security & Error Masking Rules

1. **Stack Trace Redaction:** Production environments strictly suppress Java stack traces (`trace`, `cause`) from error JSON payloads.
2. **SQL Injection Masking:** PostgreSQL error messages (e.g. `PSQLException: relation "job_postings" does not exist`) are caught by the `GlobalExceptionHandler` and replaced with generic internal error messages.
3. **Secret Redaction:** Database credentials, Redis keys, or Kafka connection strings must never leak via exception messages.
