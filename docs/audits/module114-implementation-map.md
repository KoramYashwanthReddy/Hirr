# HirrApp Module 114 — End-to-End Data Migration, Reconciliation & Legacy Integration
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit & Implementation Matrix

| Area | Existing State | Evidence | Verified Gap | Required Action |
| :--- | :--- | :--- | :--- | :--- |
| **Database Schema** | PostgreSQL schema with Flyway migrations V1 to V295_27. | `src/main/resources/db/manual/` | No unified migration tracking, batch checkpointing, or durable mapping ledger. | Create `V295_28` migration adding migration definitions, batches, checkpoints, records, and reconciliations (`INV-MIG-01`). |
| **Domain Models** | Authoritative entities for Support Tickets, Companies, Users, and Invoices. | `com.hyrrapp.modules.*` | No generic or domain-specific migration adapters to load legacy datasets safely. | Implement domain migration mappings with idempotent deduplication (`INV-MIG-02`). |
| **Batch Processing** | In-process batch processing exists in billing and background jobs. | `com.hyrrapp.modules.billing.*` | Data migrations lack bounded transactional chunking and discrete commits. | Implement `SupportMigrationBatchEntity` and bounded chunk execution (`INV-MIG-03`). |
| **Checkpointing** | Some cursor handling in analytics and event queues. | `com.hyrrapp.modules.support.*` | No durable checkpoint mechanism to resume interrupted data migrations. | Implement `SupportMigrationCheckpointEntity` and safe resume from cursor (`INV-MIG-04`). |
| **Reconciliation Engine** | Financial reconciliation in billing modules. | `com.hyrrapp.modules.billing.reconciliation` | No multi-dimensional reconciliation engine comparing counts, keys, fields, and aggregates. | Build reconciliation engine producing explicit outcomes (`INV-MIG-05`). |
| **Legacy Integration** | Webhooks and REST clients exist; no external legacy database connected. | `com.hyrrapp.common.*` | Need extensible adapters for JSON, CSV, staging tables, and REST fixtures without inventing fake external systems. | Implement safe adapters with synthetic test fixtures (`INV-MIG-01`). |
| **Tenant Isolation** | Scoped queries by `companyId` / `X-Tenant-Id`. | Domain controllers and entities | Migrated records could cross tenant boundaries without strict server-side validation. | Enforce server-side tenant boundary validation and foreign-key resolution (`INV-MIG-06`). |
| **Security & Cutover** | Role-based authorization in `SupportSecurityEvaluator`. | `SupportSecurityEvaluator.java` | Auditors could mutate migration state; production cutover lacks two-person approval. | Enforce Auditor Zero-Mutation Guard (`INV-MIG-07`) and two-person cutover approval gate (`INV-MIG-08`). |
| **Administrative Console** | SRE operational consoles exist for previous Phase 22/23 modules. | `frontend/app/*` | Operators lack an interactive UI to define, execute, monitor, and reconcile migrations. | Build SRE Migration Operations Console in `frontend/app/support-migration/`. |

---

### 2. Architecture Classification & Infrastructure Reality

#### A. Modular Monolith Architecture
HirrApp is classified as a **Modular Monolith**:
- Single Spring Boot application on Java 21 LTS compiling to `target/hyrrapp.jar`.
- Embedded static frontend assets (`frontend/`) packaged directly inside `target/classes/static`.
- The application executes as a single runtime container instance.
- **No Heavy Distributed Ingestion Tools**: We strictly preserve this monolithic architecture and avoid introducing external Airflow, Kafka Connect, or Debezium clusters. All extraction, chunked batch loading, and reconciliation runs execute safely and deterministically in-process.

#### B. Reconciliation Classification Taxonomy
The reconciliation engine compares source and target records across five dimensions (Counts, Keys, Field-level equality, Financial exact decimal aggregates, and Foreign-key relationships), categorizing outcomes into:
1. `RECONCILED`: Exact match across all dimensions; zero unresolved discrepancies.
2. `RECONCILED_WITH_APPROVED_EXCEPTIONS`: Discrepancies present but explicitly audited, justified, and approved.
3. `MISMATCH_FOUND`: Detected discrepancy in counts, keys, or field values without approval.
4. `REQUIRES_REVIEW`: Discrepancy requires manual architectural review.
5. `INSUFFICIENT_EVIDENCE`: Missing source data, failed extraction, or uncommitted batches prevent validation.
6. `BLOCKED`: Critical failure (e.g. cross-tenant leakage or corrupted foreign keys) blocking completion.

---

### 3. Invariants & Security Boundaries

1. `INV-MIG-01` (**Authoritative Migration Definition & Versioning**): All migrations must have an explicit, versioned migration definition prior to execution.
2. `INV-MIG-02` (**Zero Uncontrolled Duplicate Ingestion**): Duplicate ingestion is strictly prevented using durable source-to-target key mappings.
3. `INV-MIG-03` (**Bounded Transactional Batch Execution**): Data loading must proceed in bounded chunks (e.g. 100-500 records) with discrete commits.
4. `INV-MIG-04` (**Durable Checkpoint Resumability**): Interrupted migrations must resume from the last committed cursor position without duplicating records.
5. `INV-MIG-05` (**Evidence-Based Multi-Dimensional Reconciliation**): Multi-dimensional reconciliation is required; count equality alone is never sufficient.
6. `INV-MIG-06` (**Tenant Isolation & Relationship Integrity**): Migrated records must maintain tenant boundary scoping (`companyId`); cross-tenant mappings are quarantined.
7. `INV-MIG-07` (**Auditor Zero-Mutation Guard**): Auditor roles are strictly read-only; all mutation, execution, approval, or cutover actions are denied.
8. `INV-MIG-08` (**Controlled Cutover & Two-Person Approval Gate**): Authoritative cutover requires verified reconciliation and two-person separation of duties.

---

### 4. Implementation Deliverables

1. Database schema migration: `V295_28__data_migration_reconciliation_legacy_integration.sql`.
2. Domain entities & JPA repositories:
   - `SupportMigrationDefinitionEntity` / `SupportMigrationDefinitionRepository`
   - `SupportMigrationBatchEntity` / `SupportMigrationBatchRepository`
   - `SupportMigrationCheckpointEntity` / `SupportMigrationCheckpointRepository`
   - `SupportMigrationRecordEntity` / `SupportMigrationRecordRepository`
   - `SupportMigrationReconciliationEntity` / `SupportMigrationReconciliationRepository`
   - `SupportMigrationCutoverEntity` / `SupportMigrationCutoverRepository`
3. Core service layer & DTOs:
   - `SupportDataMigrationService` / `SupportDataMigrationServiceImpl`
   - Adapters for JSON stream, CSV stream, staging tables, and REST fixtures.
   - Batch runner, checkpoint manager, multi-dimensional reconciliation engine.
4. Security evaluator additions & URL patterns:
   - Evaluator methods in `SupportSecurityEvaluator.java`.
   - Security matcher in `SecurityConfig.java`.
5. REST Controller:
   - `SupportDataMigrationController.java` (`/api/v1/support/data-migration/**`).
6. SRE Frontend Console:
   - `frontend/app/support-migration/` (`index.html`, `migration.html`, `migration.css`, `migration.api.js`, `migration.js`).
7. Acceptance & Unit Test Suites:
   - Node acceptance suite (`frontend/tests/module114-migration.test.mjs` - 35 criteria AC-01 to AC-35 across 7 suites).
   - JUnit 5 test suite (`src/test/java/com/hyrrapp/common/migration/Module114DataMigrationTest.java` - 10 tests).

