# Module 02: Database and Data Ownership Strategy

## 1. Executive Summary

This document establishes the authoritative data ownership model and database decoupling strategy for HirrApp. Grounded in the inspection of `src/main/resources/schema.sql` (346 tables), 119 manual migrations in `db/manual/`, and per-service DDL definitions in `services/*/src/main/resources/schema.sql`, this blueprint outlines the transition from a monolithic shared database to an autonomous **Database-per-Service** architecture.

---

## 2. Current Data Access Findings

1. **Monolithic Unified Namespace**:
   - `schema.sql` defines 346 tables residing in a single PostgreSQL `public` schema.
   - Core tables carry physical foreign key constraints linking domains:
     - `job_postings.company_id` -> `companies.id`
     - `job_applications.job_id` -> `job_postings.id`
     - `job_applications.candidate_id` -> `users.id`
     - `interviews.application_id` -> `job_applications.id`
2. **Transitional Multi-Service Database**:
   - In `docker-compose.microservices.yml`, all 15 microservices connect to `jdbc:postgresql://postgres-services:5432/hyrrapp_services`.
   - Table segregation is enforced logically by application code, but not physically at the database user or instance level.
3. **Migration Mechanism**:
   - Monolith uses Spring Boot SQL initialization (`spring.sql.init.mode: always`, separator `^^^`) with Hibernate validation (`ddl-auto: validate`).
   - 119 manual migration scripts in `src/main/resources/db/manual/` record historical schema changes.
   - Migration progress is tracked via `migration_ledger_records` table (`MigrationLedgerEntity.java`).

---

## 3. Current-versus-Target Ownership Matrix

| Database Table(s) | Current Monolith Location | Current Shared Access / Violations | Proposed Owning Microservice | Target Database | Access Replacement Strategy | Extraction Difficulty |
|:---|:---|:---|:---|:---|:---|:---:|
| `users`, `user_credentials`, `identity_providers`, `refresh_tokens` | `schema.sql` lines 1-180 | Multiple services read/update `users` directly | **`hyrrapp-identity-service`** | `identity_db` | Expose `GET /internal/v1/users/{id}` and publish `UserRegisteredEvent` | Low |
| `candidate_profiles`, `resumes`, `candidate_skills`, `work_experiences` | `schema.sql` lines 240-390 | Search and Recommendation services perform direct SQL reads | **`hyrrapp-profile-service`** | `profile_db` | Asynchronous CDC/Kafka projections into Search and Recs read models | Medium |
| `companies`, `company_members`, `company_verifications`, `workspaces` | `schema.sql` lines 181-239 | Jobs service joins on `companies` to verify active tenant | **`hyrrapp-company-service`** | `company_db` | Propagate tenant context via JWT / `X-Company-ID`; cache company status in Redis | Medium |
| `job_postings`, `job_categories`, `job_skills`, `job_form_templates` | `schema.sql` lines 400-650 | Applications service queries `job_postings` during submission | **`hyrrapp-jobs-service`** | `jobs_db` | Expose `GET /internal/v1/jobs/{id}/eligibility`; publish `JobPublishedEvent` | High (FK removal) |
| `job_applications`, `application_stages`, `application_answers`, `job_offers`| `schema.sql` lines 651-890 | Interview service reads application stages directly | **`hyrrapp-applications-service`** | `applications_db` | Expose internal stage query; publish `ApplicationSubmittedEvent` and `StageChangedEvent` | High (FK removal) |
| `interviews`, `interview_participants`, `scorecards`, `rooms` | `schema.sql` lines 891-1120 | Applications service queries scorecards for hiring consensus | **`hyrrapp-interview-service`** | `interview_db` | Expose `GET /internal/v1/interviews/application/{id}/summary`; publish `ScorecardSubmittedEvent` | High |
| `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records`| `schema.sql` lines 1121-1350 | Jobs service directly checked subscription quotas in monolith | **`hyrrapp-billing-service`** | `billing_db` | Synchronous REST quota reservation (`/internal/v1/billing/quotas/consume`) | Low (Already isolated) |
| `notification_events`, `webhook_deliveries`, `notification_preferences` | `schema.sql` lines 1351-1500 | Monolith modules directly inserted notification records | **`hyrrapp-notification-service`** | `notification_db` | Consume domain events from Kafka topics; zero direct SQL inserts | Low (Already isolated) |
| `social_follows`, `user_blocks`, `profile_reports` | `schema.sql` lines 1501-1650 | Profile service inspected blocks directly | **`hyrrapp-social-service`** | `social_db` | Cache active blocks in Redis (`hirr:blocks:{userId}`); check during profile fetch | Medium |
| `chat_conversations`, `chat_messages`, `chat_participants` | `schema.sql` lines 1651-1800 | Monolith STOMP handler executed direct queries | **`hyrrapp-messaging-service`** | `messaging_db` | Isolated messaging database; WebSocket sessions decoupled from core | Medium |
| `recommendation_scores`, `talent_pools`, `candidate_pool_members` | `schema.sql` lines 1801-2050 | Monolith dashboard joined directly on recommendation tables | **`hyrrapp-recommendation-service`** | `recommendation_db` | Read-only recommendation APIs (`/api/v1/recommendations/jobs/{id}`) | Medium |
| `search_sync_ledgers`, `search_index_metadata` | `schema.sql` lines 2051-2200 | Search service shared SQL tables with monolith | **`hyrrapp-search-service`** | `search_db` (+ Elasticsearch) | Asynchronous Kafka event projection into Elasticsearch indexes | Low |
| `platform_audit_logs`, `feature_flags`, `tenant_feature_overrides` | `schema.sql` lines 2201-2400 | All monolith services appended audit logs directly | **`hyrrapp-governance-service`** | `governance_db` | Asynchronous audit ingestion via Kafka topic `hirr.governance.audit` | Low |

---

## 4. Database-per-Service Architecture Recommendation

### Recommendation:
Adopt a **Two-Stage Database Separation Pattern**:
1. **Stage 1 (Transitional - Modules 3–10)**:
   - Shared PostgreSQL 16 server hosting **isolated logical databases** (`identity_db`, `jobs_db`, `applications_db`, `billing_db`, etc.).
   - Distinct database users and passwords per microservice, granting privileges strictly to that service's database. Zero cross-database SQL permissions.
2. **Stage 2 (Production Autonomy - Modules 11–50)**:
   - High-throughput services (`jobs_db`, `applications_db`, `search_db`) migrate to dedicated physical managed database clusters (e.g. AWS RDS Multi-AZ / Cloud SQL) with independent scaling, read replicas, and maintenance windows.

### Trade-Off Analysis:

| Architectural Option | Pros | Cons | Recommendation |
|:---|:---|:---|:---:|
| **Option A: Shared Database, Shared Schema** (Current Monolith) | Simple joins, immediate transactional consistency, single backup runbook. | Catastrophic blast radius, schema lock contention, tight coupling prevents independent deployment. | **REJECT** |
| **Option B: Shared Database, Separate Schemas** | Logical separation, low operational hosting cost. | No physical resource isolation (I/O starvation), shared superuser risks accidental cross-schema joins. | **TRANSITIONAL ONLY** |
| **Option C: Separate Logical Databases, Distinct Users** | Hard connection isolation, independent schema migrations, zero cross-service joins possible. | Slightly higher connection pool overhead on database host. | **ACCEPT (Stage 1 Target)** |
| **Option D: Dedicated Physical Database Clusters** | Complete hardware and network isolation, independent point-in-time recovery, dedicated scaling. | Increased infrastructure cost and operational management overhead. | **ACCEPT (Stage 2 Production)** |

---

## 5. Cross-Service Relationship Strategy

Physical SQL foreign keys across service boundaries must be replaced with one of three proven distributed patterns:

```
+----------------------------------------------------------------------------------------------------+
| 1. Logical Scalar Identifiers                                                                      |
|    • Replace `job_applications.job_id -> job_postings.id` with `jobId: Long`                      |
|    • Referential validity validated at submission time via REST `GET /internal/v1/jobs/{id}`       |
+----------------------------------------------------------------------------------------------------+
                                                  │
                                                  ▼
+----------------------------------------------------------------------------------------------------+
| 2. Event-Driven Materialized Read Projections (CQRS)                                               |
|    • When `JobPublishedEvent` is received by Search Service, it updates its local Elasticsearch    |
|      read index without executing cross-database joins against `jobs_db`.                          |
+----------------------------------------------------------------------------------------------------+
                                                  │
                                                  ▼
+----------------------------------------------------------------------------------------------------+
| 3. Saga Orchestration for Distributed Consistency                                                  |
|    • For multi-service workflows (e.g. Job Publishing + Quota Consumption), execute a Saga via     |
|      `DefaultSagaCoordinator` with explicit compensating transactions if downstream steps fail.     |
+----------------------------------------------------------------------------------------------------+
```

---

## 6. Schema Migration & Data Migration Sequence

To migrate data without downtime or data loss, all schema changes must follow the **Expand-Contract (Parallel Run) Pattern**:

```
Step 1: EXPAND
  └── Add new logical column (e.g. `company_id_scalar`) as nullable alongside existing foreign key.
Step 2: DUAL-WRITE
  └── Applications write to both old and new columns. Background backfill copies historical records.
Step 3: READ MIGRATION
  └── Service switches reading exclusively to the new column; verifies consistency.
Step 4: CONTRACT
  └── Drop old physical foreign key constraint and deprecated column via forward migration script.
```

### Migration Ledger & Checkpointing:
- Every table migration must register an entry in `migration_ledger_records`:
  - `migration_id`: Unique identifier (e.g. `MIG-JOBS-001`).
  - `source_domain`: `monolith`.
  - `target_domain`: `hyrrapp-jobs-service`.
  - `phase`: `EXPAND` -> `BACKFILL` -> `VERIFIED` -> `CONTRACTED`.
  - `last_processed_id`: Cursor tracking incremental batch migration.

---

## 7. PostgreSQL Safety Invariants (Mandatory)

1. **Host Port 5432 Protection**: Developer host port 5432 must never be modified, wiped, or bound by microservices test suites. All tests must execute against isolated in-memory H2 or ephemeral dynamic containers.
2. **Zero Destructive Migrations**: Production migration scripts must never issue `DROP TABLE`, `TRUNCATE`, or `ALTER TABLE ... DROP COLUMN` without prior multi-release deprecation and complete data archival.
3. **Rollback Pre-requisites**: Every forward DDL script must have a corresponding, tested rollback script in `scripts/recovery/`.

