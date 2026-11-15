# Versioned REST API Contracts & Inter-Service Communication Standards

## 1. Executive Summary

This architecture document formally specifies the REST API design standards, API versioning strategy, request/response schema governance, and synchronous inter-service communication contracts for the HirrApp recruitment and enterprise support platform.

In alignment with **ADR-0001 (Modular Monolith Baseline)** and **ADR-0002 (In-Process Domain Event Bus)**:
1. **Explicit Producer-Consumer Agreements:** REST API contracts serve as explicit boundaries between producers and consumers. Internal persistence representations (JPA entities) are strictly decoupled from API schemas using dedicated request and response Data Transfer Objects (DTOs).
2. **Canonical Versioning Standard:** Public and authenticated REST endpoints follow URI path versioning with the canonical prefix `/api/v1/`. Legacy unversioned endpoints are documented in the API Deprecation Registry with automated deprecation headers (`Sunset`, `Warning`).
3. **Synchronous Inter-Service Mesh Standards:** Where independent services or internal modules communicate synchronously, communication is governed by signed REST clients (`InternalHmacSigner`) or in-process interface facades. Direct internal communication bypasses public gateway hops while enforcing service-to-service authorization.

---

## 2. API Contract Inventory & Classification

The API landscape comprises four authoritative classifications:

| Classification | Base Path Standard | Authentication Standard | Primary Consumers |
| :--- | :--- | :--- | :--- |
| **External Public** | `/api/auth/**`, `/api/v1/jobs/search/**` | Unauthenticated / Public | Web/Mobile Guests, Syndication Feeds |
| **External Authenticated** | `/api/v1/applications/**`, `/api/v1/billing/**` | Bearer JWT Context | Authenticated Candidates & Recruiters |
| **Administrative Restricted**| `/api/v1/support/**`, `/api/admin/**` | `ADMIN` / `SUPER_ADMIN` Roles | Internal Administrators & Architecture Tools |
| **Internal Mesh Restricted** | `/internal/**` | `ROLE_INTERNAL_SERVICE` + HMAC | Microservices & Internal Background Daemons |

---

## 3. REST API Design Conventions

### 3.1 Resource & URI Naming
- Collections use plural nouns: `/api/v1/jobs`, `/api/v1/applications`.
- Single resources use primary identifiers: `/api/v1/jobs/{id}`.
- Sub-resources represent dependent domains: `/api/v1/jobs/{id}/verification-evidence`.
- Compound words in URIs use kebab-case (e.g. `skills-gap`, `verification-evidence`).

### 3.2 HTTP Status Code Semantics
- `200 OK`: Successful read or synchronous update.
- `201 Created`: Resource successfully created, returning canonical representation.
- `204 No Content`: Successful deletion or action with no returned payload.
- `400 Bad Request`: Input validation failure, accompanied by field-level error breakdown.
- `401 Unauthorized`: Missing, expired, or invalid authentication credentials.
- `403 Forbidden`: Authenticated identity lacks sufficient RBAC privileges or fails tenant boundary checks.
- `404 Not Found`: Resource does not exist or is invisible due to tenant isolation.
- `409 Conflict`: Business rule violation, unique constraint failure, or optimistic lock conflict.
- `500 Internal Server Error`: Unexpected runtime failure (sanitized error details, correlation ID preserved).

### 3.3 Standardized Error Response (`RFC-7807` Aligned)
All 4xx and 5xx outcomes must adhere to the standardized `ErrorResponse` schema:
```json
{
  "success": false,
  "status": 400,
  "error": "Bad Request",
  "code": "VALIDATION_ERROR",
  "message": "Input validation failed for request payload",
  "path": "/api/v1/applications",
  "fieldErrors": {
    "resumeId": "must not be null",
    "coverLetter": "length must be between 10 and 2000 characters"
  },
  "correlationId": "4a7f29b1-e283-49d7-8321-72901c1284a0",
  "timestamp": "2026-11-13T12:00:00Z"
}
```

---

## 4. Multi-Tenancy & Security Invariants

1. **DTO Decoupling Invariant:** Direct serialization of JPA entities is prohibited. All controller endpoints must map entities to explicit DTOs.
2. **Tenant Context Validation:** For any tenant-scoped endpoint, tenancy context (`TenantContextHolder`) is extracted from verified JWT claims or signed headers. User-supplied tenant IDs in request bodies are verified against the caller's authorized tenancy boundary.
3. **Internal Route Protection:** Endpoints under `/internal/**` require `ROLE_INTERNAL_SERVICE` and are blocked from external public internet ingress at the gateway perimeter.

---

## 5. Backward Compatibility & Version Migration

- **Additive Changes:** Adding optional request fields, new response fields, or new endpoints is considered non-breaking.
- **Breaking Changes:** Removing fields, renaming attributes, modifying data types, or adding required request fields requires a major version increment (e.g. `/api/v2/`).
- **Deprecation Lifecycle:** Deprecated routes must be registered in the `ApiDeprecationRegistry` and emit HTTP `Sunset` and `Warning` headers for a minimum grace period of 90 days before decommission.

---

## 6. Verification & Governance

All REST API contracts are cataloged in [api-contract-inventory.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/api-contract-inventory.json) and inspected via the **HirrApp API Contract Governance Center** frontend dashboard.

