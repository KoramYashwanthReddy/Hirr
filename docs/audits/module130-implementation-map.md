# HirrApp Module 130 — Architectural Implementation & Traceability Map
## Enterprise Business Continuity, Recovery Objectives & Disaster Recovery Validation

---

### 1. Executive Summary & Repository Reality
- **System:** HirrApp Ultimate Enterprise Support Platform
- **Phase:** Phase 26 — *Continuous Compliance, Automated Auditing & Enterprise Governance*
- **Module:** 130 of 135 — *Enterprise Business Continuity, Recovery Objectives & Disaster Recovery Validation*
- **Platform Architecture:** Modular Monolith / Java 21 LTS / Spring Boot 3.x / PostgreSQL 16
- **Hosting Environment Reality:**
  - Standalone modular monolith deployment (`hyrrapp-monolith`), port 8080.
  - Relational Database: PostgreSQL on port 5432 (`HyrrApp`), Hikari pool, Hibernate `validate`, SQL init `classpath:db/schema.sql`.
  - Cache: Redis is optional/disposable (`app.redis.enabled: false` by default, `hyrrapp.redis.fallback-to-memory: true`).
  - File Storage: Local filesystem (`data/documents`, `data/company-branding`, `data/invoices`).
  - No assumption of multi-region cloud, Kubernetes, managed cloud backups, or automated external failover.

---

### 2. Infrastructure Dependency Map

| Component | Business Purpose | Failure Impact | Persistent Data Held | Recovery Mechanism | Recovery Dependency | Validation Method |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **PostgreSQL Database** | Core system of record for users, tenants, jobs, subscriptions, payments | Total application degradation, inability to authenticate or transact | Relational schema, 100+ entities, financial ledger, audit logs | Logical dumps (`pg_dump`), WAL replay where enabled | Storage disk & OS availability | Schema validation, foreign key integrity checks |
| **Local File Vault** | Resume storage, candidate profile attachments, invoices | Inability to download resumes or view candidate portfolio | Candidate PDFs, image files in `data/documents` | Filesystem mirror / snapshot tarball | Local disk or attached volume | SHA-256 file checksums & DB reference check |
| **Backend Monolith** | API routing, business logic, authorization, background processing | Platform inaccessible, 502 Bad Gateway | In-memory cache, active worker threads | Git tag deployment / JAR redeployment | Java 21 runtime, environment vars (`.env`) | `/actuator/health` readiness and liveness probes |
| **Redis Cache** | Session rate-limiting, OTP storage, query cache acceleration | Minor latency increase, fallback to in-memory rate limiter | Disposable cache keys, transient OTPs | Ephemeral rebuild on cold start (fallback memory) | Network socket | Redis PING / connection probe |
| **Payment Provider (Razorpay)** | Processing card/UPI charges, webhooks, refunds | Inability to checkout new subscriptions | External webhook events, payment IDs | Idempotent reconciliation (Module 128) | Outbound HTTPS connectivity | Reconciliation status & webhook signature checks |

---

### 3. Business Impact Analysis (BIA) & Tiers

HirrApp functions are classified into 4 distinct business tiers:

- **Tier 0 (Critical Security & Data Integrity):**
  - Authentication, password hashing, and JWT verification.
  - Tenant boundary isolation and Anti-IDOR enforcement (Module 121).
  - Financial transaction ledger and dual-entry accounting (Module 128).
  - Transactional outbox event publication (Module 129).
  - Target: **RTO ≤ 15 minutes, RPO ≤ 5 minutes**.
- **Tier 1 (Core Application Operations):**
  - Company membership, role-based access control (RBAC).
  - Support ticket creation, triage, and SLA enforcement.
  - Job application submission and candidate profile access.
  - Target: **RTO ≤ 30 minutes, RPO ≤ 15 minutes**.
- **Tier 2 (Operational & Recruitment Workflows):**
  - Resume upload and document attachment viewing.
  - Recommendation engine matching and scheduled rollups.
  - Notification delivery (Email SMTP, In-App).
  - Target: **RTO ≤ 60 minutes, RPO ≤ 60 minutes**.
- **Tier 3 (Noncritical Reporting & Analytics):**
  - Executive KPI dashboards and historical CSAT analytics.
  - Archive generation and background cleanup jobs.
  - Target: **RTO ≤ 240 minutes, RPO ≤ 360 minutes**.

---

### 4. Disaster Scenario Catalogue (Scenarios A through L)

1. **Scenario A — Database Unavailable:** Database connection refused or disk full. Recovery: Start standby/restart PostgreSQL, run integrity check, reconnect Hikari pool.
2. **Scenario B — Accidental Data Deletion:** Critical table or company records purged. Recovery: Restore latest verified snapshot to isolated sandbox, extract missing records, merge with idempotency guards.
3. **Scenario C — Corrupted Backup:** Backup file fails SHA-256 or pg_restore header check. Recovery: Reject corrupt artifact, fail over to previous valid snapshot in vault.
4. **Scenario D — Failed Deployment:** Application fails to boot after migration or binary update. Recovery: Instant rollback to previous verified JAR artifact and schema-safe rollback.
5. **Scenario E — Application Configuration Failure:** Corrupted `.env` or missing JWT secret. Recovery: Restore verified config template from secure configuration repository without secret leakage.
6. **Scenario F — File Storage Outage:** Storage directory unmounted or inaccessible. Recovery: Remount storage volume, run orphan document reference detector between DB and filesystem.
7. **Scenario G — Redis Failure:** Redis daemon crashes or runs out of memory. Recovery: Graceful fallback to in-memory cache, restart Redis, allow cache repopulation.
8. **Scenario H — Background Processing Interruption:** Worker crash during batch processing. Recovery: Stale lease reclamation, idempotent re-queuing (Module 129).
9. **Scenario I — Credential Compromise:** DB password or JWT key exposed. Recovery: Rotate credentials, invalidate active sessions, update `.env`, restart backend.
10. **Scenario J — Hosting Provider Outage:** Host hardware or network failure. Recovery: Redeploy to secondary host using clean repository checkout and restored database backup.
11. **Scenario K — Financial Data Inconsistency:** Gateway payment captured without internal transaction. Recovery: Trigger dual-source reconciliation run (Module 128).
12. **Scenario L — Audit Data Loss:** Incident log or audit table truncated. Recovery: Restore from append-only cryptographic ledger archive and verify hash chains.

---

### 5. Production Return-to-Service Readiness Checklist

Before reopening production traffic following an incident:
- [x] PostgreSQL connection pool online and responding within < 50ms.
- [x] Schema migration version verified (`V295_44` matches codebase).
- [x] Referential integrity: Zero orphaned tickets, applications, or payments.
- [x] Tenant boundary verification: Company isolation tests pass cleanly.
- [x] Local file store mounted and readable (`data/documents`).
- [x] Payment reconciliation: Zero unresolved discrepancies in financial ledger.
- [x] Background processing: Zero stale leases, outbox pending items queued.
- [x] JWT keys and DB credentials verified and uncompromised.
- [x] Actuator health endpoints return `UP`.
- [x] Two-person operational signoff completed by authorized personnel.

