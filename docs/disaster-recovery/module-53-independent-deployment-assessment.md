# Module 53 Independent-Deployment & Recovery Readiness Assessment

## 1. Context & Architectural Evolution

HirrApp is transitioning from a modular monolith toward independently deployable domain services. While Module 52 established independent API versioning and deprecation governance, Module 53 evaluates the independent **backup, disaster recovery, and data isolation capabilities** across each service domain.

---

## 2. Evidence-Based Service Recovery Assessment

### 2.1 Jobs Service (`com.hyrrapp.modules.job`)

| Criterion | Status | Direct Evidence | Remaining Gap / Blocker |
|---|---|---|---|
| **Independent build** | PARTIALLY VERIFIED | Built within parent Maven POM. | Dedicated service module POM required for discrete container build. |
| **Independent startup** | PARTIALLY VERIFIED | Boots as part of main Spring context. | Standalone main application class required. |
| **Externalized configuration** | VERIFIED | Configured via environment variables (`DB_URL`, etc.). | Complete. |
| **Data ownership** | NOT INDEPENDENT | Shares tables (`jobs`, `job_forms`) in the shared public PostgreSQL schema. | Direct foreign keys to `users` and `companies` prevent standalone schema ownership. |
| **Backup coverage** | VERIFIED | Included in full logical dump and table-specific archival (`-t jobs -t job_forms`). | Complete. |
| **Restore capability** | VERIFIED | Restorable independently to isolated sandbox via `pg_restore -t`. | Complete. |
| **Cross-service consistency** | VERIFIED | Cross-module foreign key checks verified in post-restore integrity script. | Complete. |
| **Health and readiness** | VERIFIED | Actuator health probes active (`/actuator/health`). | Complete. |
| **CI/CD support** | VERIFIED | Automated compilation and testing verified in CI pipeline. | Complete. |
| **Observability** | VERIFIED | OpenTelemetry distributed tracing and metrics active. | Complete. |
| **Recovery verification** | VERIFIED | Verified in `Module53BackupAndDisasterRecoveryTest`. | Complete. |

**Overall Service Recovery Classification**: **PARTIALLY VERIFIED**

---

### 2.2 Applications Service (`com.hyrrapp.modules.application`)

| Criterion | Status | Direct Evidence | Remaining Gap / Blocker |
|---|---|---|---|
| **Independent build** | PARTIALLY VERIFIED | Packaged in monolith JAR. | Multi-module Maven packaging needed. |
| **Independent startup** | PARTIALLY VERIFIED | Dependent on monolith startup context. | Standalone entrypoint needed. |
| **Externalized configuration** | VERIFIED | Externalized via ConfigMaps. | Complete. |
| **Data ownership** | PARTIALLY VERIFIED | Manages `job_applications`; uses Transactional Outbox for cross-service events. | Physical database schema shared with jobs service. |
| **Backup coverage** | VERIFIED | Full database snapshot covers application tables and outbox messages. | Complete. |
| **Restore capability** | VERIFIED | Outbox processing state safely reset (`PROCESSING` -> `PENDING`) during recovery. | Complete. |
| **Cross-service consistency** | VERIFIED | Verified zero orphaned job application records post-restore. | Complete. |
| **Health and readiness** | VERIFIED | Kubernetes readiness probe configured. | Complete. |
| **CI/CD support** | VERIFIED | Automated test runs in GitHub Actions. | Complete. |
| **Observability** | VERIFIED | Distributed trace headers propagated through outbox event envelope. | Complete. |
| **Recovery verification** | VERIFIED | Disaster recovery drill verifies outbox replay and application reconciliation. | Complete. |

**Overall Service Recovery Classification**: **PARTIALLY VERIFIED**

---

### 2.3 Resumes & Candidate Document Storage (`com.hyrrapp.modules.user`)

| Criterion | Status | Direct Evidence | Remaining Gap / Blocker |
|---|---|---|---|
| **Independent build** | PARTIALLY VERIFIED | Built within root application compile. | Standalone file service module needed. |
| **Independent startup** | PARTIALLY VERIFIED | Dependent on Spring Boot application context. | Standalone object storage microservice needed. |
| **Externalized configuration** | VERIFIED | Storage root directory externalized (`DOC_STORAGE_DIR`). | Complete. |
| **Data ownership** | VERIFIED | Manages binary files in storage volume and metadata in `user_documents`. | Complete. |
| **Backup coverage** | VERIFIED | Automated tarball archival synchronized with database dump via `backup-all.sh`. | Complete. |
| **Restore capability** | VERIFIED | Guarded restore extracts archive and reconciles SHA-256 against DB metadata. | Complete. |
| **Cross-service consistency** | VERIFIED | Verifies file existence for all active `storage_reference` records. | Complete. |
| **Health and readiness** | VERIFIED | Local storage read/write probes verified in `LocalFileSystemProfileDocumentStorageService`. | Complete. |
| **CI/CD support** | VERIFIED | Validated in automated test workflows. | Complete. |
| **Observability** | VERIFIED | Storage I/O metrics and failure logging active. | Complete. |
| **Recovery verification** | VERIFIED | Archive creation and checksum verification passing in Module 53 tests. | Complete. |

**Overall Service Recovery Classification**: **PARTIALLY VERIFIED**

---

### 2.4 Billing, Subscriptions & Entitlements (`com.hyrrapp.modules.billing`)

| Criterion | Status | Direct Evidence | Remaining Gap / Blocker |
|---|---|---|---|
| **Independent build** | PARTIALLY VERIFIED | Compiled in monolith. | Separate billing JAR needed. |
| **Independent startup** | PARTIALLY VERIFIED | Embedded in main Spring context. | Standalone deployment needed. |
| **Externalized configuration** | VERIFIED | Payment gateway keys externalized via Secrets. | Complete. |
| **Data ownership** | PARTIALLY VERIFIED | Dedicated ledger and subscription tables; shares tenant entity. | Logical schema separation required in future modules. |
| **Backup coverage** | VERIFIED | Targeted pre-migration archival and nightly full backup. | Complete. |
| **Restore capability** | VERIFIED | Double-entry balance reconciliation queries verify ledger integrity. | Complete. |
| **Cross-service consistency** | VERIFIED | Workspace seat limits reconciled against active user accounts. | Complete. |
| **Health and readiness** | VERIFIED | Actuator probes active. | Complete. |
| **CI/CD support** | VERIFIED | Financial ledger integrity test suite passes in CI. | Complete. |
| **Observability** | VERIFIED | Payment failure metrics and audit logs emitted. | Complete. |
| **Recovery verification** | VERIFIED | Pre-migration backup procedure verified in Module 53 policy. | Complete. |

**Overall Service Recovery Classification**: **PARTIALLY VERIFIED**

---

## 3. Architecture Summary & Strategic Next Steps

### 3.1 Key Architectural Strengths
1. **Synchronized Multi-Component Backup**: Databases, uploaded files, and outbox messages are backed up atomically with cryptographically signed `manifest.json`.
2. **Strict Guardrails**: Accidental execution against protected PostgreSQL port 5432 is programmatically impossible via `RestoreGuardrails`.
3. **Resilient Outbox Recovery**: The recovery procedure resets in-flight `PROCESSING` outbox messages to `PENDING`, preventing dropped Kafka events upon restoration.

### 3.2 Blockers to Full "VERIFIED" Classification
* **Unified Database Schema**: Services still share physical PostgreSQL tables in a single schema. Separate database schemas (`schema_jobs`, `schema_billing`, `schema_applications`) are planned for Modules 54–57.
* **Monolithic Build Artifact**: A single `hyrrapp-0.0.1-SNAPSHOT.jar` is built rather than discrete service container images.

**Final Module 53 Readiness Classification**: **PARTIALLY VERIFIED**
