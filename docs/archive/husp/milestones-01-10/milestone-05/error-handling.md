# MODULE 05: ERROR HANDLING AND EXCEPTION TRANSLATION STANDARDS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Centralized Exception Handling Architecture

All REST controllers in `hyrrapp-search-service` delegate unhandled exceptions to `com.hyrrapp.search.config.SearchExceptionHandler` (`@RestControllerAdvice`).

### Architectural Invariants:
1. **Zero Stack Trace Leaks**: Internal Java exceptions (e.g., `NullPointerException`, `SQLException`, `OpenSearchException`, `ConnectException`) must never expose internal package hierarchies, database URLs, or cluster node IPs to API consumers.
2. **Standardized Response Envelope**: All errors are serialized into `ApiResponse<T>` with `success: false`.
3. **HTTP Status Code Semantic Parity**:
   - `400 Bad Request`: Client-side syntax error, unparseable JSON, type mismatch, illegal parameter.
   - `401 Unauthorized`: Missing or expired Bearer JWT token.
   - `403 Forbidden`: Authenticated user lacks required role or cross-tenant access.
   - `404 Not Found`: Target entity or projection does not exist.
   - `405 Method Not Allowed`: Incorrect HTTP verb (e.g. `PUT` on GET search).
   - `500 Internal Server Error`: Server-side unhandled exception (sanitized generic error message).

---

## 2. Standard Error Response Payloads

### A. Parameter / Validation Error (HTTP 400)
```json
{
  "success": false,
  "code": "VALIDATION_ERROR",
  "message": "Validation failed: page: Page index must not be negative",
  "data": {
    "page": "Page index must not be negative"
  },
  "timestamp": "2026-11-01T20:30:44"
}
```

### B. Access Denied (HTTP 403)
```json
{
  "success": false,
  "code": "ACCESS_DENIED",
  "message": "Access denied: insufficient permissions to access search domain",
  "timestamp": "2026-11-01T20:30:44"
}
```

### C. Method Not Allowed (HTTP 405)
```json
{
  "success": false,
  "code": "METHOD_NOT_ALLOWED",
  "message": "HTTP method 'PUT' is not supported for this search endpoint",
  "timestamp": "2026-11-01T20:30:44"
}
```

### D. Internal Server Error (HTTP 500)
```json
{
  "success": false,
  "code": "INTERNAL_SERVER_ERROR",
  "message": "An unexpected error occurred while processing the search request",
  "timestamp": "2026-11-01T20:30:44"
}
```

---

## 3. Verified Exception Handler Test Evidence

Validated through `SearchExceptionHandlerTest.java` (7 unit tests executed and passed):
- `testResourceNotFoundException`: Confirmed HTTP 404 and `RESOURCE_NOT_FOUND`.
- `testAccessDeniedException`: Confirmed HTTP 403 and `ACCESS_DENIED`.
- `testIllegalArgumentException`: Confirmed HTTP 400 and `INVALID_PARAMETER`.
- `testMethodArgumentTypeMismatchException`: Confirmed HTTP 400 and parameter format message.
- `testHttpMessageNotReadableException`: Confirmed HTTP 400 and `MALFORMED_JSON`.
- `testHttpRequestMethodNotSupportedException`: Confirmed HTTP 405 and `METHOD_NOT_ALLOWED`.
- `testGenericException_sanitizesStackTrace`: Confirmed HTTP 500, `INTERNAL_SERVER_ERROR`, and zero leakage of database/internal text.

