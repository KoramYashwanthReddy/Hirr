# HirrApp Unified Search Platform (HUSP) — Module 63
## Advanced Query Builder and Saved Query Expressions Requirements Specification

### 1. Executive Summary & Purpose
The objective of Module 63 is to establish an enterprise-grade visual search query builder and persisted saved query engine within the HirrApp Unified Search Platform (HUSP). This capability empowers recruiters, hiring managers, company administrators, and candidates to construct sophisticated search queries across diverse domains (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, `UNIVERSAL`) without requiring manual knowledge of Boolean syntax, wildcards, or Lucene/OpenSearch query DSL.

Crucially, Module 63 operates as an additive layer atop Module 61 (Advanced Boolean Search and Query Operators) and Module 62 (Deterministic Natural-Language Search Query Parsing). It compiles visually constructed criteria into canonical Module 61 Boolean AST expressions, ensuring total reusability of existing query tokenizers, validators, OpenSearch builders, and tenant-scoped security filters.

### 2. Functional Requirements
* **FR-01: Domain-Specific Field Discovery**:
  - The system must provide an API endpoint returning authorized searchable fields filtered by the user's active tenant and security role (`/api/v1/search/query-builder/fields?domain={domain}`).
  - Fields must declare their technical identifier, human-readable label, type (`TEXT`, `NUMBER`, `DATE`, `BOOLEAN`, `MULTI_VALUE`, `LOCATION`, `RANGE`), allowed comparison operators, and whether recruiter/admin authorization is required (e.g. `salaryExpectation`, `candidateStatus`).
* **FR-02: Structured Condition & Group Composition**:
  - The query builder must support rule conditions consisting of `field`, `operator`, `value`, `secondaryValue` (for ranges), and `negated` flag.
  - The query builder must support nested condition groups joined by logical combinators (`AND`, `OR`) with group-level negation (`NOT`).
  - Max nesting depth is bounded at 5 levels; max condition count is bounded at 32 conditions.
* **FR-03: Real-Time Validation & Preview**:
  - Users must be able to validate a structured condition group prior to execution (`/api/v1/search/query-builder/validate`).
  - The system must generate real-time dual previews: a human-readable summary (e.g., `(Skills contains "Java" AND Experience >= 3)`) and a compiled Boolean query string (e.g., `(skills:"Java" AND experience:>=3)`) with AST parseability verification.
* **FR-04: Execution of Structured Queries**:
  - Structured query builder payloads must be directly executable against the HUSP search engine via `/api/v1/search/query-builder/execute`, honoring standard pagination, sorting, and tenant scoping.
* **FR-05: Reusable Saved Query Expressions**:
  - Authorized users can save structured expressions in PostgreSQL (`search_saved_queries`) with custom metadata (name, description, visibility, tags).
  - Visibility settings include `PRIVATE` (only creator) and `SHARED_ORGANIZATION` (visible to colleagues within the same tenant).
  - Complete lifecycle operations: Save, Update, Duplicate (creates a private copy with `"(Copy)"` suffix), and Soft/Hard Delete.
* **FR-06: Execution-Time Security Revalidation**:
  - When an existing saved query is executed (`/api/v1/search/saved-queries/{id}/execute`), the server must revalidate all constituent fields and operators against the executing user's current role and tenant context. Privileged fields (e.g. candidate compensation) must trigger immediate rejection (`400 Bad Request`) if executed by unauthorized roles.

### 3. Non-Functional Requirements & Guardrails
* **Zero AI / LLM Integration**: The query builder, validation engine, and compiler must remain 100% deterministic, type-safe, and rule-based. No probabilistic language models or external AI services.
* **Database Persistence Standards**: Saved queries must be persisted in PostgreSQL. Redis is prohibited as a primary datastore for saved queries and may only serve as a transient cache.
* **Performance SLAs**:
  - Metadata discovery: $< 15$ ms.
  - Query compilation and validation: $< 10$ ms.
  - Saved query CRUD operations: $< 50$ ms.
  - End-to-end execution: $< 120$ ms (p95).
* **Multi-Tenant Isolation**: Every saved query record strictly binds to `tenant_id`. Cross-tenant queries are blocked at both database query and application service levels.

### 4. Traceability to Acceptance Criteria
- **AC-01 to AC-03**: Field registry, metadata descriptors, role-based visibility.
- **AC-04 to AC-07**: Condition building, typed operators, nested groups, negation.
- **AC-08 to AC-11**: Validation limits, dual preview, compilation, direct execution.
- **AC-12 to AC-15**: PostgreSQL persistence, saved query lifecycle (save, update, duplicate, delete).
- **AC-16 to AC-18**: Multi-tenant isolation, sharing scopes, execution-time revalidation.
- **AC-19 to AC-22**: Frontend query builder modal, condition row controls, preview sync, drawer.
- **AC-23 to AC-25**: Performance SLAs, backward compatibility, enterprise production readiness.

