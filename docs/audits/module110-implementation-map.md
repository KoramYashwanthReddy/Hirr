# HirrApp Module 110 — Backup, Disaster Recovery, Service Resilience & Recovery Verification
## Technical Implementation Map & Architecture Governance

---

### 1. Mandatory Repository Audit & Recovery-Readiness Assessment

| Area | Existing Capability | Evidence | Verified Gap | Required Implementation |
| :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL Backups** | Standard connection pools (HikariCP) and Flyway migrations | `application.yml`, `db/migration/` | Lacks automated policy-driven logical/physical backup execution and metadata tracking | Implement `support_backup_policies` and `SupportBackupRecoveryService` backup executor (`INV-BDR-01`) |
| **Backup Storage** | Local filesystem attachments and Spring Resource loading | `StorageProperties.java` | Lacks designated isolated backup artifact storage location and manifest registry | Define dedicated protected backup directory with strict least-privilege path traversal guards |
| **Encryption** | AES-256-GCM envelope encryption for secrets (Module 104) | `SupportSecretsEncryptionService` | Lacks backup artifact encryption status tracking and key separation enforcement | Integrate encryption metadata, SHA-256 integrity verification, and key reference isolation (`INV-BDR-08`) |
| **Backup Verification** | Ad-hoc file checks | None | No cryptographic checksum or archive structural validation | Implement SHA-256 hashing, size bounds, and structural integrity verification pipeline (`INV-BDR-01`) |
| **Retention** | Privacy data retention rules (Module 102) | `PrivacyRetentionPolicyEntity` | No backup-specific retention engine; risk of deleting the sole surviving recovery point | Implement retention engine with `INV-BDR-06` (Never delete sole surviving verified recovery point) |
| **Restore Procedures** | Manual SQL script guidance in documentation | `README.md` | Lacks auditable recovery plans, pre-condition checks, and automated drill workflows | Implement `support_recovery_plans` with 2-person approval and pre-restore validation (`INV-BDR-04`) |
| **Recovery Objectives** | Resilience timeouts & circuit breakers (Module 108) | `SupportResiliencePolicy` | No formal RPO and RTO definition, calculation, or compliance evaluation engine | Implement `support_recovery_objectives` with real timestamp-driven RPO/RTO tracking (`INV-BDR-03`) |
| **Recovery Drills** | Synthetic workload simulations (Module 109) | `SupportPerformanceBenchmark` | No isolated disaster recovery drills; risk of testing against production state | Implement safe, non-destructive restoration drills targeting isolated environments (`INV-BDR-05`) |
| **Application Consistency** | Bounded transactions across relational tables | `@Transactional` services | Multi-store consistency boundaries across PostgreSQL and Redis not formally verified | Document recovery ordering: PostgreSQL authoritative restore -> Redis cache warm-up |
| **Operational Dashboard** | Resilience and Performance SRE consoles (Modules 108-109) | `support-resilience/`, `support-performance/` | No backup and disaster recovery operations console | Create `frontend/app/support-recovery/` with live readiness status, drill runner, and approval wizard |

---

### 2. Protected Data Inventory & Criticality Classification

| Data Category | Authoritative Store | Criticality | Target RPO | Target RTO | Recovery Strategy |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Identity & Authentication** | PostgreSQL (`users`, `roles`, `tokens`) | CRITICAL | $\le 15\,\text{min}$ | $\le 15\,\text{min}$ | Point-in-time / Hot logical dump |
| **Support Tickets & Messages** | PostgreSQL (`support_tickets`, `messages`) | CRITICAL | $\le 30\,\text{min}$ | $\le 30\,\text{min}$ | Incremental / Differential logical backup |
| **Customer & Company Records** | PostgreSQL (`companies`, `verification`) | HIGH | $\le 60\,\text{min}$ | $\le 45\,\text{min}$ | Scheduled snapshot & logical dump |
| **Audit Logs & Evidence** | PostgreSQL (`support_audit_events`, etc.) | CRITICAL | $\le 15\,\text{min}$ | $\le 30\,\text{min}$ | Append-only with cryptographic hash chaining |
| **Knowledge Base Content** | PostgreSQL (`kb_articles`, `categories`) | MEDIUM | $\le 240\,\text{min}$ | $\le 60\,\text{min}$ | Daily logical export |
| **Attachments & Evidence Files** | Local / Protected File Storage | HIGH | $\le 60\,\text{min}$ | $\le 60\,\text{min}$ | Checksummed archive storage sync |
| **Redis Cache / State** | Redis 7.x In-Memory | LOW | $0\,\text{min}$ | $\le 5\,\text{min}$ | Disposable; reconstructed from PostgreSQL |

---

### 3. Core Architectural Invariants (`INV-BDR-01` to `INV-BDR-08`)

1. **INV-BDR-01 (Verified Recovery Point Integrity)**: A backup artifact is classified as a valid recovery point only after completing cryptographic SHA-256 checksum generation, minimum size verification, and structural validation. Unverified artifacts are excluded from RPO calculations.
2. **INV-BDR-02 (Concurrency & Duplicate Job Prevention)**: Concurrent executions of the same backup policy or overlapping restore operations targeting the same environment are prevented via atomic state locking.
3. **INV-BDR-03 (Bounded Recovery Point & Time Objectives)**: Critical data categories must maintain target RPO $\le 60$ minutes and target RTO $\le 30$ minutes. Measured compliance is evaluated using actual verified timestamps.
4. **INV-BDR-04 (Multi-Person Approval for Restorations)**: Recovery plans targeting operational environments mandate two-person separation of duties: the initiator cannot approve their own plan, and unapproved plans are blocked from execution.
5. **INV-BDR-05 (Strict Isolation for Recovery Drills)**: Restoration drills must execute strictly within isolated non-production environments; routine drills are prohibited from modifying the active database.
6. **INV-BDR-06 (Safe Retention & Known-Good Protection)**: Retention policies must never delete the sole surviving verified recovery point of any active data category, even if expired by age.
7. **INV-BDR-07 (Auditor Zero-Mutation Guard)**: Auditor roles (`ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`) retain read-only visibility into backup history, recovery objectives, drill results, and readiness metrics; mutations are strictly blocked.
8. **INV-BDR-08 (Immutable Audit Trail & Non-Exposure of Secrets)**: All backup executions, verification events, plan approvals, and drill results are logged with correlation IDs; encryption keys and database passwords must never be stored or logged.

---

### 4. Database Schema Design (Flyway Migration V295_24)

- `support_backup_policies`: Configurable backup rules, schedules (cron), retention periods, and verification requirements.
- `support_backup_executions`: Execution records tracking status, duration, artifact size, SHA-256 checksums, and verification state.
- `support_recovery_objectives`: RPO/RTO configuration and real-time compliance evaluation per data category.
- `support_recovery_plans`: Controlled recovery workflows enforcing multi-person approval and precondition checks.
- `support_recovery_drills`: Non-destructive recovery drill execution history with measured duration and validation results.

