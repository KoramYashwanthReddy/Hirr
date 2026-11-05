# HirrApp Notification Architecture Rules Specification

## 1. Scope & Authority

This document defines the formal, immutable architecture rules governing the `hyrrapp-notification-service` and its boundaries within the HirrApp distributed recruitment ecosystem. Every rule defined here is verified via automated fitness functions in both local developer builds and CI/CD pull request verification.

---

## 2. Architecture Rules Catalog

### ARCH-DEP-001: Package Layering & Permitted Dependency Direction
* **Category:** `DEPENDENCY_BOUNDARY`
* **Severity:** `CRITICAL`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `FALSE`
* **Specification:** 
  Inward/outward package layering must be strictly preserved:
  - `controller` packages may depend on `service`, `dto`, and `model` packages.
  - `service` packages may depend on `repository`, `dto`, `model`, and other internal domain components.
  - `model` / `entity` domain classes must NEVER depend on `controller`, `client`, or web infrastructure layers.
* **Remediation:** Refactor reverse dependencies to adhere to strict outward-inward layering.

### ARCH-DEP-002: Prohibited Monolith Package Coupling
* **Category:** `DEPENDENCY_BOUNDARY`
* **Severity:** `CRITICAL`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `FALSE`
* **Specification:** 
  Standalone microservices under `services/*` must NEVER import classes from legacy monolithic packages:
  - Forbidden: `com.careertrack.*`
  - Forbidden: `com.hyrrapp.modules.*` (e.g. `com.hyrrapp.modules.company`, `com.hyrrapp.modules.job`)
* **Remediation:** Decouple monolithic imports and communicate via public DTOs in `hyrrapp-common` or asynchronous Kafka events.

### ARCH-DEP-003: Shared Contracts Zero-Persistence Invariant
* **Category:** `DEPENDENCY_BOUNDARY`
* **Severity:** `CRITICAL`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `FALSE`
* **Specification:** 
  The shared library `services/hyrrapp-common` must contain ZERO JPA entities, tables, database repositories, or persistence mechanisms. It must only contain stateless POJOs, record contracts, event schemas, and cross-cutting utilities.
* **Remediation:** Relocate database models to owning domain service modules.

### ARCH-DATA-001: Service-Owned Persistence & Repository Boundary
* **Category:** `DATA_OWNERSHIP`
* **Severity:** `HIGH`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `TRUE` (Requires Architecture Board review)
* **Specification:** 
  Spring Data repositories (`@Repository` interfaces) must remain internal to the owning microservice and must not be exposed across service boundaries or bypassed by external components.
* **Remediation:** Encapsulate database queries behind domain service interfaces.

### ARCH-DATA-002: Database Port & Non-Destructive Storage Invariant
* **Category:** `DATA_OWNERSHIP`
* **Severity:** `CRITICAL`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `TRUE` (Dev/Test host port mapping only)
* **Specification:** 
  PostgreSQL database instances must maintain connection integrity on port 5432. Drop database, truncate table without where clauses, or schema wipes are strictly prohibited in production and CI automation.
* **Remediation:** Ensure migration scripts use Liquibase/Flyway incremental migrations.

### ARCH-SEC-001: Administrative Security Perimeter Enforcement
* **Category:** `SECURITY_ISOLATION`
* **Severity:** `CRITICAL`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `FALSE`
* **Specification:** 
  All admin controllers (`Admin*Controller` or mapped under `/api/admin/**`) must enforce strict method-level or class-level `@PreAuthorize` access control requiring `ADMIN`, `SUPERADMIN`, `SUPER_ADMIN`, or `INTERNAL_SERVICE` roles.
* **Remediation:** Add `@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")` to unprotected admin endpoints.

### ARCH-SEC-002: Tenant Isolation & Company Context Propagation
* **Category:** `SECURITY_ISOLATION`
* **Severity:** `HIGH`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `TRUE`
* **Specification:** 
  All multi-tenant database operations must resolve and enforce tenant / company scope (`companyId` / `tenantId`) from the validated JWT security context or asynchronous event metadata.
* **Remediation:** Inject and query with tenant filters to prevent cross-tenant data leakage.

### ARCH-REL-001: Graceful Degradation & Fallback Circuit Breakers
* **Category:** `RELIABILITY_OBSERVABILITY`
* **Severity:** `HIGH`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `TRUE`
* **Specification:** 
  Outbound synchronous integrations (e.g. Mailgun, SendGrid, Twilio, external webhook dispatchers) must configure explicit HTTP timeouts (connect <= 2s, read <= 5s) and circuit breaker fallbacks.
* **Remediation:** Wrap remote calls with Resilience4j circuit breakers and secondary fallback providers.

### ARCH-REL-002: Metric Tag Cardinality Governance
* **Category:** `RELIABILITY_OBSERVABILITY`
* **Severity:** `MEDIUM`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `TRUE`
* **Specification:** 
  Micrometer / Prometheus metric tags must NEVER include high-cardinality dimensions such as user IDs, email addresses, UUIDs, or raw exception stack traces.
* **Remediation:** Aggregate metric tags into bounded enumerations (e.g., status codes, error classes, channel types).

### ARCH-REL-003: Redis Non-Destructive Invariant
* **Category:** `RELIABILITY_OBSERVABILITY`
* **Severity:** `CRITICAL`
* **Enforcement Stage:** `CI_MERGE_GATE`
* **Waiver Permitted:** `FALSE`
* **Specification:** 
  Strict ban on `FLUSHALL` and `FLUSHDB` in application source code, configuration classes, scripts, and deployment automation. Cache invalidation must use explicit key prefixes or pattern-bounded deletions.
* **Remediation:** Replace flush commands with targeted cache evictions via Spring `@CacheEvict` or Redis key scanning.

