# Contract Compatibility & Schema Evolution Policy
## Rigorous Standards for Forward, Backward, and Full Schema Compatibility Across Microservices

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** CONTRACT-REGISTRY-COMPATIBILITY  
**Module:** 03 of 50 — API & Event Contract Registry  
**Status:** Canonical Reference  

---

## 1. Compatibility Invariant

> **Contract Evolution Rule:**
> No schema change may require the simultaneous, lock-step deployment of both a service provider and its consumers. Every service must be deployable independently at any time.

---

## 2. Compatibility Matrix & Classification

| Compatibility Type | Definition | HirrApp Application Scope |
|---|---|---|
| **Backward Compatible** | A new consumer can successfully process messages/payloads produced by an older producer. | REST API responses (frontend consumers); Kafka consumers reading historical events. |
| **Forward Compatible** | An older consumer can successfully process messages/payloads produced by a newer producer. | Kafka consumers during rolling deployments while producers are upgraded first. |
| **Full Compatibility** | Both Backward and Forward compatible simultaneously. | **Mandatory for all Apache Kafka Domain Event Schemas.** |

---

## 3. Strict Rules for Additive & Breaking Changes

### 3.1 Permitted Additive Changes (Non-Breaking)
The following modifications do NOT break compatibility:
- Adding a new optional property to an existing event schema or REST response.
- Adding a new enum constant (provided consumers handle default/unknown enum cases).
- Adding a new HTTP query parameter marked `@RequestParam(required = false)`.
- Adding a new endpoint to an existing controller.

### 3.2 Prohibited Breaking Changes
The following modifications are strictly FORBIDDEN within a schema version:
- Deleting an existing property from a request or response DTO.
- Renaming an existing field (e.g. changing `jobTitle` to `title`).
- Changing a field's primitive type (e.g. `Integer` to `String`, or `Long` to `UUID`).
- Changing an optional field to required.
- Modifying the semantic meaning of an existing field.

---

## 4. Verification & CI/CD Approval Gates

To enforce contract compatibility before merging code:
1. **Automated Schema Diff Gate:** CI runs contract verification comparing the PR's JSON Schemas against the `main` branch.
2. **OpenAPI Spec Validation:** CI runs Spectral / Swagger CLI linting on all OpenAPI specs in `schemas/openapi/`.
3. **Pact / Spring Cloud Contract Stubs:** Provider tests verify that changes do not break consumer contract stubs.
4. **Architectural Sign-off:** Any PR introducing a new major version (`/v2` or `schemaVersion: 2`) requires sign-off from the API Governance Lead and Principal Architect.
