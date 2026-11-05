# HUSP Module 53 — Prerequisite Audit & Architectural Inventory

## 1. Executive Summary & Audit Scope

Module 53 establishes the API and Event Contract Evolution framework for the Hirr Unified Search Platform (HUSP). As search features evolve across the 60-module HUSP roadmap, producers (domain services, recruiters, administrators, applicants) and consumers (frontend web applications, ingestion listeners, reporting pipelines) must evolve without unexpected breaking changes, silent data corruption, authorization regressions, or indexing desynchronization.

The foundational tenet of HUSP contract governance is:
**PostgreSQL is the sole authoritative source of truth. OpenSearch clusters and indices are derived, transient projections. Redis is an ephemeral performance tier. Apache Kafka is an asynchronous event transport backbone.**

Contract changes must never assume that all producers and consumers can be upgraded simultaneously. Systems must be engineered for backward compatibility (new versions consume historical contracts) and forward compatibility (older versions safely tolerate additive, non-breaking modifications).

---

## 2. Technology Baseline & Environment Inventory

- **Repository Root**: `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Active Git Branch**: `main`
- **Current Commit**: `5bcd6c95` (Applications completed and included in the subscription model)
- **Java Runtime**: Java 21.0.12 LTS (OpenJDK 64-Bit Server VM, Oracle Corporation)
- **Build Tool**: Apache Maven 3.9.16
- **Framework Baseline**: Spring Boot 3.3.5 / Spring Security 6 / Spring Kafka 3.x
- **Search Engine**: OpenSearch 2.11+ (Derivation tier)
- **Cache**: Redis 7.x (Ephemeral tier)
- **Frontend Architecture**: Vanilla ES6 JavaScript modules with custom API client (`/js/core/api-client.js`)

---

## 3. Review of Upstream Module Contracts (Modules 1–52)

- **Module 5 & 18 (Search API Standards & Unified Search API)**:
  Established `POST /api/v1/search` with typed `UnifiedSearchRequest` and `UnifiedSearchResponse`. Request validation enforces query length (max 200 chars), canonical entity allowlists (`job`, `candidate`, `company`, `document`), filter allowlists, and sort allowlists. Unknown fields are captured via `@JsonAnySetter` to prevent unvalidated DSL injection.
- **Module 6 (Canonical Search Document Model & Entity Registry)**:
  Established `SearchDocumentEnvelope` with typed fields, `SearchEntityType`, and `schemaVersion`.
- **Module 13 & 14 (Outbox CDC & Kafka Search Event Backbone)**:
  Established `HuspKafkaTopicCatalog` with governed topic names (`husp.events.jobs.v1`, `husp.events.candidates.v1`, `husp.events.companies.v1`, `husp.events.content.v1`), associated DLT topics, and standardized header contracts (`X-Event-ID`, `X-Tenant-ID`, `X-Aggregate-Type`, `X-Aggregate-ID`, `X-Aggregate-Version`, `X-Correlation-ID`, `X-Schema-Version`).
- **Module 15 & 16 (Search Ingestion Workers & Idempotency)**:
  `SearchIngestionWorker` consumes Kafka events with manual offset acknowledgment, evaluates deduplication against `SearchInboxEvent`, and applies stale-event guards using `aggregateVersion`.
- **Module 37 & 42 (Search Authorization & Cross-Role Permissions)**:
  Enforces server-side tenant isolation. Client-supplied `tenantId` in request bodies is explicitly prohibited from overriding the authenticated `SearchPrincipal.companyId`. Attempts to spoof tenant contexts trigger `AccessDeniedException`.
- **Module 44 (Search Security, Privacy, and Data Deletion)**:
  Establishes `SearchTombstone` anti-resurrection guarantees for GDPR/CCPA erased entities. Contract updates must never bypass tombstone suppression.
- **Module 50, 51 & 52 (Deployment, Index Migration & Disaster Recovery)**:
  Defines phased blue/green cutover, atomic alias redirection, dual-write shadow indexing, consistency verification gates, and degraded fallback to `LocalProjectionSearchEngine`.

---

## 4. Contract Governance Baseline Findings

1. **Jackson Deserialization Resilience**:
   In `SearchConfiguration.java`, `DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES` is set to `false`. This provides a resilient foundation for forward compatibility: newer fields added to response DTOs or event payloads will not break older consumers.
2. **Event Schema Versioning Gap Remediated in Module 53**:
   Prior to Module 53, `SearchIngestionWorker` hardcoded `schemaVersion(1)` and did not validate the `X-Schema-Version` header or `schemaVersion` JSON field. In Module 53, `SearchIngestionWorker` actively inspects and validates schema versions (supporting version 1 and 2), gracefully routing unsupported major versions to DLT.
3. **API Contract Versioning Introduced**:
   `UnifiedSearchRequest` and `UnifiedSearchResponse` now explicitly declare `apiVersion = "v1"`. Clients omitting the field default safely to `"v1"`, while clients sending an explicit version are validated.

