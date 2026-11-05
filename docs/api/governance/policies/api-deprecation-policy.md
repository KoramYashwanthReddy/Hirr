# HirrApp API Deprecation, Sunset & Retirement Policy

## 1. Objectives

This policy establishes the formal engineering and governance procedures for gracefully phasing out, sun-setting, and retiring legacy or superseded API endpoints across **HirrApp** (`careertrack-backend`).

By enforcing automated deprecation signaling and lifecycle state management, HirrApp protects web frontend users, mobile clients, and third-party ATS partners from abrupt service disruptions while maintaining an agile velocity for backend microservice decomposition.

---

## 2. HTTP Deprecation Standard (RFC 8594 & IETF Draft)

HirrApp strictly follows the IETF HTTP API Deprecation standard (RFC 8594 / `draft-ietf-httpapi-deprecation-header-04`).

When an endpoint is marked as `DEPRECATED` or `SUNSET_SCHEDULED`, the server's Spring MVC interceptor (`ApiDeprecationInterceptor`) automatically injects the following standardized HTTP response headers:

### 2.1 The `Deprecation` Header
Indicates that the endpoint or API representation is deprecated:
```http
Deprecation: true
```
*(Optionally can supply an RFC 3339 date `@1761350400` indicating the date deprecation took effect).*

### 2.2 The `Sunset` Header
Specifies the date and time after which the endpoint may no longer be available and will be decommissioned:
```http
Sunset: Tue, 01 Dec 2026 23:59:59 GMT
```
* **Constraint**: The `Sunset` header is only emitted once an approved retirement date has been authorized by the API Governance Board and registered in `ApiDeprecationRegistry`.

### 2.3 The `Link` Header
Supplies semantic relationship links directing callers to documentation and successor resources:
```http
Link: </api/v1/jobs>; rel="successor-version", <https://docs.hyrrapp.com/api/migration>; rel="deprecation"
```

---

## 3. Deprecation Lifecycle & Status Behavior

The `ApiLifecycleState` enum dictates both server execution behavior and client status codes:

| Lifecycle State | HTTP Status Code | Response Body | HTTP Headers Injected | Client Expectation |
|---|---|---|---|---|
| **ACTIVE** | 200, 201, etc. | Standard Domain Payload | Normal headers | Primary production API |
| **DEPRECATED** | 200, 201, etc. | Standard Domain Payload | `Deprecation: true`, `Link: rel="successor-version"` | Migrate to successor version before sunset date |
| **SUNSET_SCHEDULED** | 200, 201, etc. | Standard Domain Payload | `Deprecation: true`, `Sunset: <date>`, `Link` | Urgent migration required; shutdown date locked |
| **RETIRED** | **410 Gone** | RFC-7807 Error JSON (`API_RETIRED`) | `Link: <successor>; rel="successor-version"` | Endpoint permanently decommissioned. Call successor. |
| **EMERGENCY_DISABLED** | **403 Forbidden** | RFC-7807 Error JSON (`API_EMERGENCY_DISABLED`) | None | Immediate shutdown for security/exploit reasons |

---

## 4. Centralized Deprecation Registry

All API endpoints are tracked in a high-performance in-memory registry: `com.hyrrapp.common.versioning.ApiDeprecationRegistry`.

### 4.1 Registry Metadata Fields
Each registered endpoint maintains:
* `method`: HTTP method (`GET`, `POST`, `PUT`, `DELETE`, etc.)
* `pathPattern`: Canonical Spring MVC route template (e.g., `/api/jobs`, `/api/v1/jobs`)
* `version`: API version identifier (`v0`, `v1`, `v2`)
* `lifecycle`: Active `ApiLifecycleState`
* `deprecatedAt`: Instant deprecation became active
* `sunsetDate`: Scheduled shutdown date (`Instant`), or null
* `successorVersion`: Replacement URI path (e.g., `/api/v1/jobs`)
* `docUrl`: Direct link to migration guide
* `deprecationReason`: Human-readable explanation
* `invocationCount`: Atomic counter tracking requests to deprecated route
* `lastInvokedAt`: Timestamp of the most recent client invocation

### 4.2 Automated Controller Scanning
At application startup, `ApiDeprecationRegistry` automatically scans all registered `@RestController` beans and handler methods. Any class or method annotated with `@ApiDeprecated` is automatically ingested into the registry.

---

## 5. Decommissioning & Retirement Process

```
   [Phase 1] Announcement & Deprecation
   * Endpoint annotated with @ApiDeprecated
   * Added to registry as DEPRECATED
   * Deprecation: true headers active
   * Minimum duration: 6 months
           |
           v
   [Phase 2] Sunset Scheduled
   * Sunset date approved by API Governance Board
   * State updated to SUNSET_SCHEDULED
   * Sunset: <date> header emitted
   * Telemetry alerts on active consumers
   * Minimum duration: 6 months
           |
           v
   [Phase 3] Formal Retirement
   * State changed to RETIRED via Super Admin Governance API or configuration
   * Interceptor halts requests immediately with HTTP 410 Gone
   * Underlying controller method never invoked
   * Telemetry records retired invocation spikes
           |
           v
   [Phase 4] Code Removal
   * Legacy controller code and mappings removed in subsequent major release.
```

---

## 6. Super Admin Governance API

HirrApp exposes secure governance endpoints restricted to `ROLE_SUPER_ADMIN` under `/api/v1/admin/api-governance/`:

1. `GET /api/v1/admin/api-governance/endpoints`:
   List all tracked API endpoints, their lifecycle state, successor paths, and invocation metrics.
2. `GET /api/v1/admin/api-governance/deprecated`:
   Retrieve all currently deprecated, sunset scheduled, or retired APIs.
3. `PUT /api/v1/admin/api-governance/endpoints/{method}/state`:
   Dynamically transition an endpoint's lifecycle state (e.g., promoting `DEPRECATED` to `SUNSET_SCHEDULED` or triggering `EMERGENCY_DISABLED`).
