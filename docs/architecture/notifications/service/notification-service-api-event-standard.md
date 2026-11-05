# HirrApp Microservices API & Event Integration Standard

## 1. REST API Conventions

All microservices provisioned under the Golden Path align with the Module 41 contract governance policies:

### 1.1 URL Structure & Versioning
- **Canonical Path**: `/api/v1/{domain-resources}` (plural nouns, kebab-case).
- **Public Endpoints**: `/api/v1/public/**`.
- **Administrative Endpoints**: `/api/v1/admin/**` guarded with `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN')")`.
- **Internal Microservice Endpoints**: `/internal/**` guarded by HMAC token checks.

### 1.2 Canonical API Response Envelope
Every controller handler returns `ResponseEntity<ApiResponse<T>>` using `com.hyrrapp.common.api.ApiResponse`:

```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "Resource created successfully",
  "data": {
    "id": "uuid-v4",
    "name": "Example Item"
  },
  "timestamp": "2026-11-01T01:00:00"
}
```

### 1.3 Standard Error Format
Error responses follow `com.hyrrapp.common.api.ErrorResponse` or `ApiResponse.error(code, message)`:

```json
{
  "success": false,
  "code": "VALIDATION_ERROR",
  "message": "Validation failed for input fields",
  "data": {
    "name": "Item name is required"
  },
  "timestamp": "2026-11-01T01:00:00"
}
```

---

## 2. Asynchronous Event Integration Conventions

For event-driven services publishing or consuming domain events over the message bus:

### 2.1 Standard Event Envelope
```json
{
  "eventId": "uuid-v4",
  "eventType": "domain.entity.action",
  "schemaVersion": "1.0.0",
  "occurredAt": "2026-11-01T01:00:00Z",
  "tenantId": 10,
  "producer": "hyrrapp-domain-service",
  "correlationId": "trace-parent-uuid",
  "payload": {},
  "metadata": {}
}
```

### 2.2 Event Consumer Invariants:
1. **Idempotency**: Consumers must record `eventId` in an inbox table or Redis set before mutating local state to avoid duplicate processing on broker retries.
2. **Tolerant Reader**: Jackson deserialization must ignore unknown fields (`FAIL_ON_UNKNOWN_PROPERTIES: false`).
3. **Dead-Letter Queue (DLQ)**: Poison pill payloads that fail schema validation after 3 retry attempts must be routed to a dead-letter queue with diagnostic headers.

