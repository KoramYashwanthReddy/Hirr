# API Contract Governance

## 1. Overview

This document specifies the enterprise API contract governance standards for the HirrApp platform. These rules govern public REST endpoints, internal service-to-service endpoints, OpenAPI documentation, versioning lifecycles, and DTO-to-domain separation.

---

## 2. API Versioning Policy

HirrApp adopts **URI path versioning** as its primary versioning strategy:

```
Public Endpoints:    /api/v{major}/{domain}/{resource}
Internal Endpoints:  /internal/v{major}/{domain}/{resource}  (or /internal/{domain}/...)
```

### 2.1 Versioning Rules

1. **Current Active Version**: `/api/v1/` is the active production baseline for all public and internal domains.
2. **Version Increments**: Major version increments (`/api/v2/`) are reserved exclusively for breaking contract changes that cannot be accommodated through non-breaking additive evolution.
3. **Internal Endpoints**: Internal endpoints must never be exposed without internal authentication (`InternalServiceSecurityFilter`).
4. **No Premature Versioning**: New endpoints must not be created under `/v2/` unless there is a confirmed, tested compatibility break that requires maintaining `/v1/` concurrently.

### 2.2 Backward Compatibility Definitions

| Change Type | Classification | Policy | Example |
|---|---|---|---|
| **Add optional request parameter / field** | Backward-Compatible | Allowed in current version (`/v1`) | Adding optional `departmentFilter` to GET `/api/v1/jobs` |
| **Add new response field** | Backward-Compatible | Allowed in current version (`/v1`) | Adding `applicantCount` to Job response DTO |
| **Add new endpoint** | Backward-Compatible | Allowed in current version (`/v1`) | Adding POST `/api/v1/jobs/{id}/archive` |
| **Remove response field** | Breaking Change | Prohibited in current version; requires deprecation window or `/v2` | Removing `salaryCurrency` |
| **Rename existing field** | Breaking Change | Prohibited in current version | Renaming `jobId` to `id` |
| **Change field data type** | Breaking Change | Prohibited in current version | Changing `jobId` from Long to UUID string |
| **Make optional request field mandatory** | Breaking Change | Prohibited in current version | Making `coverLetter` required |
| **Change HTTP status code semantics** | Breaking Change | Prohibited in current version | Returning 404 instead of 400 for bad parameter |

---

## 3. Deprecation & Sunset Lifecycle

When an existing API contract must be changed in a breaking manner:

1. **Deprecation Notice**:
   - The endpoint method is annotated with `@Deprecated(since = "...", forRemoval = true)`.
   - The HTTP response includes the standard `Deprecation: true` and `Sunset: <RFC-1123-date>` response headers.
   - The deprecation is documented in the OpenAPI specification description.
2. **Migration Period**:
   - The deprecated endpoint is maintained concurrently with the replacement endpoint for a minimum of 180 days in production.
   - Analytics metrics track consumption of the deprecated endpoint to identify lagging consumers.
3. **Sunset & Removal**:
   - After the sunset window expires and consumer traffic drops below SLA thresholds, the endpoint returns HTTP `410 Gone`.
   - The endpoint is permanently removed in the subsequent planned release.

---

## 4. OpenAPI Specification Governance

1. **Specification Format**: OpenAPI 3.0.3 compliant JSON/YAML schemas.
2. **Endpoint Publication**:
   - Monolith OpenAPI catalog: `/api/super-admin/docs/openapi`.
   - Gateway route definitions: `/api/v1/gateway/routes`.
3. **Documentation Integrity**:
   - All public controllers must use `@Operation`, `@ApiResponse`, and `@Parameter` annotations where appropriate.
   - Specifications must accurately reflect real controller parameters, request bodies, and error responses.
   - Internal administrative or debug endpoints must not be published as public unauthenticated APIs.

---

## 5. DTO & Domain Model Separation

To prevent internal database changes from silently breaking public API contracts:

1. **JPA Entities Must Never Be Returned Directly**:
   - Controllers must never return JPA `@Entity` instances in `ResponseEntity` or `ApiResponse`.
   - All request bodies must map to dedicated `*Request` or `*Command` DTOs with Jakarta Bean Validation (`@Valid`, `@NotNull`, `@Size`, etc.).
   - All response payloads must map to dedicated `*Response` or `*Dto` classes.
2. **Sensitive Field Filtering**:
   - Passwords, password hashes, OTPs, cryptographic secrets, internal JPA versions (`@Version`), and private payment tokens must never appear in DTOs.
3. **No JPA Entities in Shared Libraries**:
   - `hyrrapp-common` must remain a pure contract, DTO, exception, and communication library. It must never contain `@Entity` classes or database repositories.
