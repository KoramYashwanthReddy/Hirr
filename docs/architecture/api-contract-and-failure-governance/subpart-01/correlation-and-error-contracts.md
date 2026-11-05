# Correlation IDs & Standardized Error Contracts

## 1. Correlation & Distributed Tracing Architecture

End-to-end observability across the HirrApp distributed architecture relies on transparent correlation and trace propagation across every HTTP boundary, log entry, and domain event envelope.

---

## 2. Header Contract & Sanitization Rules

### 2.1 Supported Tracing Headers

| Header | Description | Standard | Propagation Scope |
|---|---|---|---|
| `X-Correlation-ID` | Primary business transaction correlation identifier | Enterprise Standard | Gateway → Internal REST → Event Envelope |
| `X-Request-ID` | Hop-specific or individual request identifier | HTTP Convention | Echoed in response headers |
| `traceparent` | W3C distributed trace context (`00-{traceId}-{spanId}-{flags}`) | W3C Recommendation | Inter-service HTTP calls |

### 2.2 Hostile Header Sanitization (`CorrelationContext.sanitizeOrGenerate`)
To prevent HTTP header injection, log forging, or SQL injection attacks via correlation headers:
- Inbound headers are validated against `^[a-zA-Z0-9\-_]{8,64}$`.
- Characters containing spaces, semicolons, quotes, `<script>`, or SQL fragments are strictly rejected.
- When an invalid or empty header is encountered, `CorrelationContext` automatically generates a cryptographically random UUIDv4.
- Untrusted inbound headers (`X-Tenant-ID`, `X-Caller-Service`) from external clients are stripped at the gateway perimeter and cannot override authenticated context.

---

## 3. Standardized Error Response Contract

All HirrApp public and internal REST APIs return errors using a standardized, predictable schema based on RFC 7807 (Problem Details):

```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Validation failed for one or more fields",
  "path": "/api/v1/jobs",
  "correlationId": "req-987654-abcd",
  "timestamp": "2026-10-23T14:35:00.123Z",
  "fieldErrors": {
    "title": "Job title is mandatory",
    "salaryMin": "Minimum salary must be greater than zero"
  }
}
```

### 3.1 Field Specifications

| Field | Type | Mandatory | Description |
|---|---|---|---|
| `success` | boolean | Yes | Always `false` for error responses. |
| `status` | int | Yes | Standard HTTP status code (400, 401, 403, 404, 409, 422, 500). |
| `error` | String | Yes | Standard HTTP reason phrase (`Bad Request`, `Forbidden`). |
| `code` | String | Yes | Stable machine-readable application error code (`VALIDATION_ERROR`, `TENANT_ACCESS_DENIED`). |
| `message` | String | Yes | Safe, sanitized human-readable error description. |
| `path` | String | Yes | Request URI where the failure occurred. |
| `correlationId` | String | Yes | Distributed correlation ID for log tracing. |
| `timestamp` | ISO-8601 Instant | Yes | UTC timestamp when the error occurred. |
| `fieldErrors` | Map<String, String>| No | Field-level validation constraints (present for validation errors). |

---

## 4. Information Exposure & Sanitization Guardrails

To prevent reconnaissance and security vulnerabilities:

1. **Zero Stack Traces**:
   - Production error responses never contain Java stack traces, nested exception class names, or source file line numbers.
2. **Zero SQL Leakage**:
   - Database syntax errors, table names, column names, constraint names, or PostgreSQL driver messages (`org.postgresql`, `org.hibernate`) must never be forwarded to clients.
   - Internal database exceptions are caught by global exception handlers (`GlobalExceptionHandler`, `BaseExceptionHandler`), logged with correlation context, and replaced with sanitized generic messages quoting the `correlationId`.
3. **Automated Verification**:
   - Enforced by [`Module04ApiAndEventContractGuardrailTest#testErrorResponseSanitizationAndContract`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/api/Module04ApiAndEventContractGuardrailTest.java).
