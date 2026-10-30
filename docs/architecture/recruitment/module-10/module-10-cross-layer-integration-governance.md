# HirrApp Module 10 — Cross-Layer Integration Governance

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-cross-layer-integration-governance.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Enterprise Architect & Full-Stack Integration Lead  

---

## 1. Architectural Integration Principles

In HirrApp, a recruitment feature is never considered complete merely because a backend service compiles or a frontend mock UI renders static cards. 

Every feature delivered in Modules 11–45 must adhere to explicit cross-layer contracts spanning **Database, Backend, API, Frontend, Redis, and Asynchronous Events**:

```
[ FRONTEND LAYER (HTML5 / Vanilla ES6 / CSS3) ]
                     |  (JSON over HTTPS / RFC 7807)
                     v
[ API & SECURITY LAYER (Spring Security / TenantContextFilter) ]
                     |  (Strongly Typed DTOs / Bean Validation)
                     v
[ SERVICE & DOMAIN LOGIC (State Machines / Invariants) ]
                     |  (ACID Transaction / Propagation.REQUIRED)
        +------------+------------+
        |                         |
        v                         v
[ POSTGRESQL DATABASE ]   [ TRANSACTIONAL OUTBOX ]
(Tables, Constraints)     (outbox_events table)
        |                         |
        v                         v
[ REDIS CACHE / LOCKS ]   [ KAFKA / REDIS STREAM BROKER ]
```

---

## 2. Layer-by-Layer Architectural Governance Rules

### 2.1 Backend Layer Mandates
1. **Controller-Service Boundary:** Controllers must contain ZERO business logic, zero direct entity mutations, and zero raw SQL. Controllers are strictly responsible for:
   - Extracting authenticated principal and tenant context.
   - Binding and validating request DTOs (`@Valid`).
   - Delegating to domain services.
   - Returning standard `ApiResponse<T>` envelopes.
2. **DTO & Entity Separation:** Entities must NEVER be exposed across API controller boundaries. Dedicated request and response DTOs are mandatory to prevent mass assignment and accidental field exposure.
3. **Transaction Management:** All write operations must declare `@Transactional(propagation = Propagation.REQUIRED)`. Transactions must be kept as short as possible; long-running network calls (S3 uploads, email sending) are strictly forbidden inside database transaction blocks.
4. **Exception Handling:** Unhandled exceptions must route through `@RestControllerAdvice` and translate into RFC 7807 Problem Details with structured error codes (`REC_ERR_*`).

### 2.2 PostgreSQL Database Governance
1. **Port Preservation:** **PostgreSQL port 5432 must be preserved at all times.** Destructive operations (`DROP TABLE`, `TRUNCATE`, `DROP DATABASE`) are strictly prohibited.
2. **Forward-Compatible Migrations (Expand & Contract Pattern):**
   - **Phase 1 (Expand):** Add new columns as `NULLABLE` or with safe defaults; add new tables; add composite indexes.
   - **Phase 2 (Migrate):** Backfill data using safe, batched SQL scripts.
   - **Phase 3 (Contract):** Add `NOT NULL` constraints and drop deprecated columns only after all running application instances have migrated.
3. **Foreign Key Integrity:** Child entities (interviews, scorecards, decisions, offers) must include composite foreign keys referencing `(parent_id, company_id)` with `ON DELETE RESTRICT` to prevent cross-tenant orphan records.

### 2.3 Frontend Integration Mandates (`/static/app/`)
1. **Canonical Vanilla JS Architecture:** HirrApp's frontend uses modular ES6 JavaScript (`apiClient.request()`). Introducing heavy frontend frameworks (React, Angular, Vue) without architectural approval is strictly prohibited.
2. **Zero Silent Fallback Mocking:** Frontend API modules must NEVER catch server errors and return static dummy arrays (such as the mock candidates in `screening.api.js` or fake offers in `offers.api.js`). Errors must bubble up to UI notification toasts with correlation IDs.
3. **Optimistic Locking with Server Rollback:** When cards are dragged on Kanban boards, client state moves optimistically but captures `expectedVersion`. If the server responds with HTTP `409 Conflict`, the UI must snap the card back to its source column and display an interactive refresh prompt.
4. **Accessible Loading & Empty States:** Every asynchronous table, card grid, or dashboard must display animated skeleton placeholders during fetch transit and informative empty-state illustrations when collections have zero records.

### 2.4 Redis Caching & Distributed Locking
1. **Mandatory Tenant Namespacing:** Every cached entity must use `hirr:company:{companyId}:{entity}:{id}`. Generic non-namespaced keys are strictly prohibited.
2. **Deterministic Invalidation:** Caches must be evicted explicitly upon domain state changes via event handlers (`CacheInvalidationService`), backed by defensive time-to-live (TTL) limits (max 15 mins for active entities).
3. **Failure Semantics:** Rate limiting fails open (logs warning); token blacklist and distributed locks fail closed (aborts operation).

### 2.5 Event-Driven Reliability & Outbox Dispatch
1. **Transactional Outbox Mandate:** All domain events must be written to `outbox_events` in the exact same transaction as the database entity state mutation. Direct synchronous broker publishing inside web request threads is prohibited.
2. **Consumer Idempotency:** Consumers must record processed events in `consumer_inbox` within their local transaction to guarantee exactly-once business side effects.

---

## 3. Definition of Done (DoD) for Implementation Modules

A user-facing capability implemented in Modules 11–36 is only considered **Done** when all five layers are verified:
1. **Database:** DDL migration verified; tables, constraints, and indexes created.
2. **Backend:** Service business logic written; unit tests pass; state transitions validated.
3. **API:** Canonical REST endpoint implemented under `/api/v1/...`; OpenAPI contract matches; RFC 7807 error handling verified.
4. **Frontend:** Static UI views wired to real API; loading, empty, success, and 409 conflict states functional; zero mock fallbacks.
5. **Security & Audit:** Tenant boundary enforced via `CompanyAccessPolicyService`; audit log emitted for mutating actions.

---

**Next Artifact:** `module-10-requirements-decisions-and-traceability-governance.md`

