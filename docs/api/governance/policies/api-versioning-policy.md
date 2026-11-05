# HirrApp API Versioning Policy

## 1. Scope & Purpose

This document defines the official API Versioning Policy for **HirrApp** (`careertrack-backend`). The purpose of this policy is to establish predictable, contract-stable, and backward-compatible evolutions of HirrApp's application programming interfaces across web frontends, internal service boundaries, mobile applications, employer ATS integrations, partner webhooks, and asynchronous message streams.

---

## 2. Canonical Versioning Strategy

### 2.1 URI-Based Versioning for REST Endpoints
HirrApp mandates **URI path versioning** for all external and domain-facing REST API endpoints:
```
/api/v{MAJOR}/{resource}
```
* **Active Standard**: All active endpoints must follow the `/api/v1/...` format (e.g., `/api/v1/jobs`, `/api/v1/applications`, `/api/v1/interviews`).
* **Major Version Increments**: An increment from `v1` to `v2` is reserved exclusively for **breaking changes** that cannot be accommodated within the existing contract using backward-compatible extensions.
* **Minor & Patch Revisions**: Minor backward-compatible features and bug fixes do not increment the URI. They are documented in the OpenAPI specification and release notes under semantic versioning (`v1.1.0`, `v1.2.0`).

### 2.2 Internal Service-to-Service Contracts
For internal microservice boundaries (e.g., Jobs Service, Applications Service, Recommendation Engine):
* Service-to-service REST calls MUST use the service's current major version URI (e.g., `/api/v1/internal/subscriptions/verify`).
* Shared domain events published over Kafka or transactional outbox MUST include schema versioning attributes in the event envelope (`metadata.schemaVersion: "1.0.0"`).

### 2.3 Webhooks and External Ingestion
* Webhook ingestion endpoints (e.g., `/api/v1/webhooks/ats/{provider}`) must be versioned in the URI.
* Outgoing webhooks to employers must specify the payload schema version in the HTTP header `X-Hirr-Webhook-Version: 1.0` or in the JSON payload envelope.

---

## 3. Definition of Breaking vs. Non-Breaking Changes

### 3.1 Non-Breaking (Backward-Compatible) Changes
A change is backward-compatible if an existing client consuming the contract continues to operate without modification or failure. Permitted non-breaking changes include:
1. **Adding an optional field** to a request body or query parameter.
2. **Adding a new field** to a response DTO (clients are required to ignore unknown JSON fields via standard Jackson configuration `FAIL_ON_UNKNOWN_PROPERTIES=false`).
3. **Adding a completely new endpoint** (e.g., introducing `/api/v1/jobs/batch-export`).
4. **Adding optional pagination, filtering, or sorting parameters** while preserving existing default behaviors and sort order.
5. **Adding new enum values** where consumers have implemented default fallbacks, or in responses explicitly documented as open-ended.
6. **Performance optimizations** that do not alter the external JSON contract or HTTP status code.

### 3.2 Breaking Changes
Any modification that could cause an existing client or integration to fail is classified as a breaking change and requires a new major API version (`v2`):
1. **Removing or renaming an endpoint**, HTTP method, or URL path.
2. **Removing or renaming a field** in a request or response DTO.
3. **Changing the data type or semantic format** of a field (e.g., changing a date string from ISO-8601 `YYYY-MM-DD` to epoch milliseconds).
4. **Making an optional request parameter mandatory**.
5. **Tightening validation constraints** on existing input fields (e.g., reducing max string length from 255 to 50).
6. **Altering HTTP status codes** (e.g., changing an existing `200 OK` with null body to a `204 No Content`, or changing error response structures).
7. **Changing authentication or role authorization prerequisites** that revoke access previously granted to a role.
8. **Changing default pagination sizes or ordering guarantees** relied upon by frontend infinite scroll components.

---

## 4. API Lifecycle States

Every API endpoint registered in HirrApp progresses through defined lifecycle states:

```
+-------+       +--------+       +------------+       +------------------+       +---------+
| DRAFT | ----> | ACTIVE | ----> | DEPRECATED | ----> | SUNSET_SCHEDULED | ----> | RETIRED |
+-------+       +--------+       +------------+       +------------------+       +---------+
                                        \                                             ^
                                         \--------[ EMERGENCY_DISABLED ]-------------/
```

1. **DRAFT**:
   - Contract under development or internal staging testing.
   - Guarded by `@ApiVersion(lifecycle = ApiLifecycleState.DRAFT)` and role-restricted to system developers.
2. **ACTIVE**:
   - Production-ready, fully supported, and recommended for all consumers.
   - Guaranteed stability and backward compatibility.
3. **DEPRECATED**:
   - Superseded by a newer endpoint or version (`successorVersion`).
   - Remains 100% operational with identical business logic.
   - Injects RFC-8594 standard headers: `Deprecation: true` and `Link: <successor>; rel="successor-version"`.
4. **SUNSET_SCHEDULED**:
   - Deprecation grace period has advanced; an approved shutdown date is published.
   - Injects `Sunset: <HTTP-date>` and migration documentation links.
5. **RETIRED**:
   - Endpoint has been decommissioned.
   - Interceptor short-circuits request with **HTTP 410 Gone** and RFC-7807 compliant error details directing callers to the replacement API.
6. **EMERGENCY_DISABLED**:
   - Deactivated immediately due to critical security vulnerability, data leakage risk, or zero-day exploit.
   - Returns **HTTP 403 Forbidden** or **503 Service Unavailable** with incident reference.

---

## 5. Deprecation & Sunset Timelines

| Consumer Type | Minimum Deprecation Notice | Minimum Sunset Grace Period | Notification Channels |
|---|---|---|---|
| **Public & Web Frontend** | 6 months | 12 months | Developer Portal, HTTP Headers, Release Notes |
| **Partner & ATS Integrations** | 12 months | 18 months | Direct Partner Email, ATS Developer Portal, Webhook warnings |
| **Internal Microservices** | 3 months | 6 months | Internal RFC, Slack/Discord Engineering, Contract Test CI |
| **Security Retirement** | 0 days (Immediate) | 0 days | Security Bulletin, System Incident Dashboard |

---

## 6. Contract Ownership & Review Process

1. **API Governance Team**:
   - Must approve any transition to `DEPRECATED`, `SUNSET_SCHEDULED`, or `RETIRED`.
   - Conducts automated API breaking-change detection during CI pull requests using contract diffing.
2. **Domain Service Owners**:
   - Own endpoint design, OpenAPI documentation annotations (`@Operation`, `@ApiResponse`), and DTO backwards compatibility.
3. **Frontend Integration Leads**:
   - Review proposed deprecation headers to ensure `http-client.js` and UI dashboards transition cleanly before sunset dates.
