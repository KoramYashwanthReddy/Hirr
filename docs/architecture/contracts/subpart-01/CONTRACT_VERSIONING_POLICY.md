# API & Event Contract Versioning Policy
## Formal Versioning Standards, Evolution Invariants, and Deprecation Governance

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-VERSIONING  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Executive Summary & Versioning Taxonomy

In a distributed microservices ecosystem, service providers and consumers must evolve independently. This policy enforces strict versioning governance across both **Synchronous REST APIs** and **Asynchronous Apache Kafka Events**.

---

## 2. REST API Versioning Policy

### 2.1 Versioning Strategy: URI Path Versioning
HirrApp mandates explicit URI path versioning for all major contract releases:
- **Public Client Endpoints:** `/api/v{major}/*` (e.g. `/api/v1/jobs`, `/api/v1/applications`)
  * *Legacy Monolith Exception:* Existing `/api/jobs/*` routes remain active and aliased by `hyrrapp-gateway` during migration to prevent breaking frontend clients.
- **Internal Microservice Endpoints:** `/internal/v{major}/*` (e.g. `/internal/v1/jobs/{id}/form-schema`)

### 2.2 Additive (Backward-Compatible) Changes
A change is strictly **NON-BREAKING** and does NOT require a new major version if it satisfies:
1. Adding new optional request fields (with sensible defaults).
2. Adding new response attributes (consumers must ignore unknown fields via `@JsonIgnoreProperties(ignoreUnknown = true)`).
3. Adding new endpoints to an existing controller.
4. Adding new optional query parameters.

### 2.3 Breaking Changes (Requires New Major Version)
A change is classified as **BREAKING** and requires incrementing the major version (`/v1` -> `/v2`):
1. Removing, renaming, or changing the data type of an existing field.
2. Changing an optional request field to mandatory (`required = true`).
3. Changing HTTP response status codes for existing failure scenarios.
4. Altering the semantic meaning or business logic of an existing parameter.
5. Modifying authentication, role permissions, or tenant isolation boundaries.

### 2.4 API Deprecation & Sunset Lifecycle
When a new major version is released, the legacy version enters a formal deprecation lifecycle:
1. **Deprecation Header Injection:** The gateway injects standard RFC 8594 headers on all responses from deprecated routes:
   ```http
   Deprecation: @1735689600
   Sunset: Wed, 31 Dec 2026 23:59:59 GMT
   Link: </api/v2/jobs>; rel="successor-version"
   ```
2. **Minimum Migration Windows:**
   - **Public Client APIs:** Minimum **90 calendar days** from formal deprecation to decommissioning.
   - **Internal Service APIs:** Minimum **30 calendar days** from formal deprecation to decommissioning.
3. **Sunset Execution:** At the sunset date, the gateway returns HTTP `410 Gone` with a link to the successor version.

---

## 3. Kafka Domain Event Versioning Policy

### 3.1 Event Envelope Versioning
Every event published to Apache Kafka carries an explicit integer schema version in its canonical envelope:
```json
{
  "eventType": "job.published",
  "eventVersion": 1,
  ...
}
```

### 3.2 Kafka Schema Evolution Rules (Full Compatibility)
To prevent event consumers from crashing when reading historical or newly published messages, all event schemas adhere to **FULL COMPATIBILITY** (both forward and backward compatible):
1. **Consumers Must Tolerate Unknown Fields:** All deserializers are configured with Jackson's `FAIL_ON_UNKNOWN_PROPERTIES = false`.
2. **Producers Cannot Delete Fields:** Existing payload fields must never be removed from schema version $N$.
3. **New Fields Must Be Nullable/Optional:** Any newly added field must have a default value or be nullable.
4. **Topic Version Suffixes for Breaking Changes:** If an event's semantic meaning fundamentally breaks compatibility, a new topic version is introduced (e.g., `hyrrapp.jobs.lifecycle.v2`), and the producer dual-publishes during the transition window.

---

## 4. Shared Contracts Library (`hyrrapp-shared-contracts`) Governance

1. **Version Tracking:** The shared contracts library follows Semantic Versioning (`MAJOR.MINOR.PATCH`).
   - `PATCH`: Documentation fixes, internal helper adjustments.
   - `MINOR`: New event schemas, new DTO attributes (backward-compatible).
   - `MAJOR`: Breaking signature changes or contract deprecations.
2. **Package Boundaries:**
   - Contains: API request/response DTOs, Event payloads, Enums, `ErrorCode`.
   - FORBIDDEN: JPA entities, repositories, Spring `@Service` beans, database configurations.
