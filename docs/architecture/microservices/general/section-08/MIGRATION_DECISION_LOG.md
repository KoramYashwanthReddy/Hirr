# Migration Architecture Decision Log (MADR)
## Formal Architecture Decision Records for the HirrApp Microservices Migration Control Plane

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DECISION-LOG-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Canonical Reference  

---

## Index of Migration Decisions

1. [MADR-01: Independent Migration Control Plane vs Embedded Governance Service](#madr-01-independent-migration-control-plane-vs-embedded-governance-service)
2. [MADR-02: 16-State Migration Lifecycle for Service Extractions](#madr-02-16-state-migration-lifecycle-for-service-extractions)
3. [MADR-03: SHA-256 Deterministic Bucketing for Canary Traffic Transitions](#madr-03-sha-256-deterministic-bucketing-for-canary-traffic-transitions)
4. [MADR-04: Expand-and-Contract Database Evolution with Zero Host DB Mutation](#madr-04-expand-and-contract-database-evolution-with-zero-host-db-mutation)
5. [MADR-05: Point-of-No-Return Threshold for Forward-Only Recovery](#madr-05-point-of-no-return-threshold-for-forward-only-recovery)
6. [MADR-06: Asynchronous Shadow Traffic for Read Endpoints Only](#madr-06-asynchronous-shadow-traffic-for-read-endpoints-only)
7. [MADR-07: Mandatory Automated Circuit-Broken Rollback Triggers](#madr-07-mandatory-automated-circuit-broken-rollback-triggers)
8. [MADR-08: Form Engine Schema Immutability During Application Service Migration](#madr-08-form-engine-schema-immutability-during-application-service-migration)

---

### MADR-01: Independent Migration Control Plane vs Embedded Governance Service

- **Decision ID:** `MADR-01`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Governing migration routing and canaries requires dynamic control. Embedding the control plane inside a business service (like `hyrrapp-governance-service`) creates a circular dependency: if that service fails or undergoes migration itself, the ability to control traffic or execute rollbacks is lost.
- **Decision:**
  Decouple the migration control plane from business services. Implement routing controls directly at the edge in `hyrrapp-gateway`, using externalized configuration and in-process deterministic hash bucketing.
- **Evidence:**
  `com.hyrrapp.gateway.GatewayRouteRegistry` and `GatewayForwardingService` already provide in-app routing primitives.
- **Alternatives Considered:**
  - *Build a heavy Governance Microservice first:* Rejected due to circular dependency on Identity and Database.
- **Consequences:**
  Migration controls remain operational even if downstream backend services experience outages.
- **Related Modules:** Module 04, Module 09, Module 13.

---

### MADR-02: 16-State Migration Lifecycle for Service Extractions

- **Decision ID:** `MADR-02`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Ad-hoc service extractions lead to premature cutovers, untested data divergence, and uncoordinated rollbacks.
- **Decision:**
  Enforce a formal 16-state lifecycle (`DISCOVERED` through `COMPLETED` with explicit `SHADOWING`, `CANARY`, `VERIFYING`, and `ROLLED_BACK` states) for every extracted service. Progression requires passing documented evidence gates.
- **Evidence:**
  Documented in [MIGRATION_CONTROL_PLANE.md](MIGRATION_CONTROL_PLANE.md).
- **Alternatives Considered:**
  - *Informal 3-state process (Dev -> Test -> Live):* Rejected. Fails to account for data reconciliation and canary safety.
- **Consequences:**
  Every service extraction is auditable, repeatable, and reversible.
- **Related Modules:** Modules 04, 27–41.

---

### MADR-03: SHA-256 Deterministic Bucketing for Canary Traffic Transitions

- **Decision ID:** `MADR-03`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Random percentage-based traffic routing causes users to alternate between monolith and microservice during the same browser session, leading to confusing UI state and data races.
- **Decision:**
  Use [DeterministicRolloutBucketService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/featureflag/service/DeterministicRolloutBucketService.java) to assign users to canary buckets using SHA-256 hashing modulo 10,000. Users stay pinned to their assigned implementation throughout their session.
- **Evidence:**
  `DeterministicRolloutBucketService` is implemented and verified in the codebase.
- **Alternatives Considered:**
  - *Sticky sessions via Gateway cookies:* Rejected. Fails on mobile native clients and headless API callers.
- **Consequences:**
  Session stability guaranteed with 0.01% rollout granularity and zero distributed coordination overhead.
- **Related Modules:** Module 04, Module 12, Module 49.

---

### MADR-04: Expand-and-Contract Database Evolution with Zero Host DB Mutation

- **Decision ID:** `MADR-04`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Database migrations against shared schemas risk lock contention, breaking legacy monolith queries, and causing unrecoverable data loss.
- **Decision:**
  1. Follow the 5-step Expand-and-Contract database evolution pattern.
  2. The host PostgreSQL on port 5432 is strictly read-only for migration testing. All new Flyway schemas are created in isolated databases on port 5433 (`hyrrapp_services`).
- **Evidence:**
  `docker-compose.microservices.yml` provisions isolated database containers on port 5433.
- **Alternatives Considered:**
  - *Direct in-place schema mutation on port 5432:* Rejected. Violates database safety rules.
- **Consequences:**
  Host database is 100% protected; schema changes can be tested repeatedly in ephemeral sandboxes.
- **Related Modules:** Module 04, Module 17, Module 45.

---

### MADR-05: Point-of-No-Return Threshold for Forward-Only Recovery

- **Decision ID:** `MADR-05`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Reverting traffic to the monolith does not undo external side effects (e.g. Stripe credit card charges or emails sent). Attempting a blind database rollback after irreversible operations have occurred causes severe financial and legal discrepancies.
- **Decision:**
  Define an explicit **Point-of-No-Return**. Once an extracted service executes irreversible operations (Stripe captures, candidate signed contracts), traditional rollback is banned. The team must execute **Fix-Forward Recovery** using compensating transactions.
- **Evidence:**
  Documented in [ROLLBACK_AND_RECOVERY_RUNBOOK.md](ROLLBACK_AND_RECOVERY_RUNBOOK.md).
- **Alternatives Considered:**
  - *Always attempt full database restore:* Rejected. Leads to charging customers twice or losing audit history.
- **Consequences:**
  Clear operational rules prevent cascading financial and legal liabilities during production incidents.
- **Related Modules:** Module 04, Module 38, Module 49.

---

### MADR-06: Asynchronous Shadow Traffic for Read Endpoints Only

- **Decision ID:** `MADR-06`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Shadowing production traffic is useful for verifying microservice performance and response correctness before user cutover. However, shadowing write operations triggers duplicate database inserts and duplicate notifications.
- **Decision:**
  Shadow traffic is strictly restricted to **Idempotent Read Endpoints** (`GET /api/*`). Write operations (`POST`, `PUT`, `DELETE`) are prohibited from shadow duplication.
- **Evidence:**
  Implemented via non-blocking asynchronous WebClient filters in `GatewayForwardingService`.
- **Alternatives Considered:**
  - *Shadow writes to a dummy database:* Rejected. Excessive infrastructure complexity for marginal validation benefit.
- **Consequences:**
  Zero duplicate business side effects while validating microservice read throughput and payload parity.
- **Related Modules:** Module 04, Module 13.

---

### MADR-07: Mandatory Automated Circuit-Broken Rollback Triggers

- **Decision ID:** `MADR-07`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  Relying solely on manual human observation during a canary deployment leads to delayed rollback responses during off-hours, prolonging outages.
- **Decision:**
  Configure automated circuit-breaking rollback rules at the gateway: if HTTP 5xx errors exceed 1.0% over 3 minutes, or P99 latency exceeds 1200ms over 5 minutes, the gateway automatically sets canary percentage to 0% without waiting for human intervention.
- **Evidence:**
  Resilience4j circuit breaker integration in `GatewayForwardingService` and `ResilientInternalExecutor`.
- **Alternatives Considered:**
  - *Manual rollback only:* Rejected. Increases mean time to recovery (MTTR) by 15–30 minutes.
- **Consequences:**
  Rapid containment of production anomalies, protecting the platform error budget.
- **Related Modules:** Module 04, Module 25, Module 49.

---

### MADR-08: Form Engine Schema Immutability During Application Service Migration

- **Decision ID:** `MADR-08`
- **Date:** 2026-10-24
- **Status:** **Accepted**
- **Context:**
  The Dynamic Job Form Engine links job requisition schemas to candidate submissions. If job schema updates modify historical question definitions, past candidate answers cannot be rendered correctly.
- **Decision:**
  1. `JobFormVersion` rows are immutable once published.
  2. The Application Service stores the immutable candidate answers in `form_answers_json` with a scalar `form_version_id` reference.
  3. Form definitions must be extracted to `hyrrapp-job-service` BEFORE `hyrrapp-application-service` cutover is permitted.
- **Evidence:**
  [DYNAMIC_JOB_FORM_CONTRACT.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/contracts/DYNAMIC_JOB_FORM_CONTRACT.md) and [JobFormVersion.java:45](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/entity/JobFormVersion.java#L45).
- **Alternatives Considered:**
  - *Allow dynamic re-interpretation of answers:* Rejected. Corrupts historical candidate evaluations.
- **Consequences:**
  Historical applicant data remains 100% stable regardless of recruiter schema edits.
- **Related Modules:** Module 02, Module 03, Module 04, Module 31, Module 32.
