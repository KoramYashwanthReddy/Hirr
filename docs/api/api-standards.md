# Enterprise API Standards & Contract Specification

## 1. Protocol & Resource Conventions

All public and internal HTTP APIs in HirrApp comply with enterprise RESTful design standards:

* **Protocol**: HTTPS (TLS 1.3 in production; HTTP/1.1 or HTTP/2 in local staging).
* **Base URL Conventions**:
  * Public Gateway Route: `/api/v1/{domain}/{resource}`
  * Internal Service-to-Service: `/internal/{domain}/{resource}`
* **Payload Encoding**: UTF-8 encoded JSON (`application/json;charset=UTF-8`).
* **HTTP Verbs**:
  * `GET`: Safe, idempotent retrieval of resource representations.
  * `POST`: Creation of subordinates or execution of state-machine actions.
  * `PUT`: Complete idempotent replacement of an existing resource.
  * `PATCH`: Granular, partial update of specific resource attributes.
  * `DELETE`: Idempotent removal or tombstoning of a resource.

---

## 2. Standardized Response Envelope (`ApiResponse<T>`)

Every API endpoint across all microservices returns a uniform response structure:

```json
{
  "success": true,
  "data": {
    "subscriptionId": "sub_98765",
    "companyId": 505,
    "planName": "PRO",
    "status": "ACTIVE"
  },
  "message": "Subscription retrieved successfully",
  "code": "OK",
  "timestamp": "2026-10-23T18:30:00.123Z"
}
```

### Error Representation
When an error occurs, `data` is `null` and a machine-readable `code` is provided:

```json
{
  "success": false,
  "data": null,
  "message": "Cross-tenant access attempt blocked: callerTenant=202, targetCompanyId=101",
  "code": "FORBIDDEN",
  "timestamp": "2026-10-23T18:30:01.456Z"
}
```

### Standard Error Codes
| Code | HTTP Status | Meaning |
|---|---|---|
| `OK` | `200 OK` / `201 Created` | Request completed successfully |
| `BAD_REQUEST` | `400 Bad Request` | Malformed JSON or schema validation failure |
| `UNAUTHORIZED` | `401 Unauthorized` | Missing, invalid, or expired authentication token / signature |
| `FORBIDDEN` | `403 Forbidden` | Valid credentials but insufficient privileges or cross-tenant violation |
| `NOT_FOUND` | `404 Not Found` | Requested resource ID does not exist |
| `CONFLICT` | `409 Conflict` | Unique constraint violation (e.g., duplicate email or idempotency key) |
| `GATEWAY_ROUTING_FAILURE` | `502 Bad Gateway` | Downstream microservice unreachable or returned non-responsive error |
| `INTERNAL_ERROR` | `500 Internal Error` | Unhandled runtime exception; sensitive stack trace suppressed |

---

## 3. Pagination, Sorting & Filtering

Collections must be queried using standardized query parameters:
* `page`: 0-indexed page number (default: `0`).
* `size`: Page size limit (default: `20`, max: `100`).
* `sort`: Format `field,asc` or `field,desc`.

```json
{
  "success": true,
  "data": {
    "content": [...],
    "page": 0,
    "size": 20,
    "totalElements": 142,
    "totalPages": 8,
    "last": false
  },
  "message": "Resource list retrieved",
  "code": "OK",
  "timestamp": "2026-10-23T18:30:00Z"
}
```
