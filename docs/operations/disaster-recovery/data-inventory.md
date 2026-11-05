# Module 53 — Data Asset Inventory & Persistence Architecture

## 1. Executive Summary

This inventory establishes a comprehensive catalog of all authoritative, derived, ephemeral, and configuration data assets in **HirrApp** (`careertrack-backend`).

Understanding exact storage locations, data ownership, transactional semantics, and recovery dependencies is foundational to designing reliable backup and disaster recovery mechanisms while HirrApp transitions toward independently deployable domain services.

---

## 2. Comprehensive Data Asset Inventory

| Data Asset | Actual Storage Engine / Path | Owning Service / Module | Criticality | Classification | Backup & Recovery Method | Integrity & Reconciliation Checks |
|---|---|---|---|---|---|---|
| **Users & Authentication** | PostgreSQL (`users`, `user_roles`, `user_tokens`) | Identity / Auth (`modules.auth`) | **CRITICAL** | Durable Business Data | Logical PostgreSQL snapshot (`pg_dump`) | Unique email check, BCrypt hash validity, tenant assignment |
| **Tenant & Company Workspaces** | PostgreSQL (`companies`, `tenants`, `workspaces`) | Company (`modules.company`) | **CRITICAL** | Durable Business Data | Logical PostgreSQL snapshot (`pg_dump`) | Workspace isolation, tenant ID foreign key consistency |
| **Jobs & Dynamic Forms** | PostgreSQL (`jobs`, `job_forms`, `job_form_fields`, `job_form_responses`) | Jobs (`modules.job`) | **CRITICAL** | Durable Business Data | Logical PostgreSQL snapshot (`pg_dump`) | Form version references, required field constraints |
| **Candidate Applications** | PostgreSQL (`job_applications`, `application_stage_history`) | Applications (`modules.application`) | **CRITICAL** | Durable Business Data | Logical PostgreSQL snapshot with outbox event synchronization | Foreign key consistency to `jobs.id` and `users.id` |
| **Transactional Outbox Events** | PostgreSQL (`transactional_outbox`, `inbox_messages`) | Event Infrastructure (`common.persistence`) | **CRITICAL** | Event Processing State | PostgreSQL snapshot; reset in-flight `PROCESSING` to `PENDING` | Unprocessed message count, deduplication key uniqueness |
| **Interviews & Calendar Slots** | PostgreSQL (`interviews`, `calendar_events`, `calendar_reminders`) | Interviews & Calendar (`modules.calendar`) | **HIGH** | Durable Business Data | Table-level and full database dumps | Foreign key consistency: `interviews.calendar_event_id` -> `calendar_events.id` |
| **Billing & Subscriptions** | PostgreSQL (`subscriptions`, `invoices`, `payment_ledgers`, `workspace_entitlements`) | Billing & Payments (`modules.billing`) | **CRITICAL** | Durable Financial Data | Point-in-time recovery & full snapshot | Double-entry ledger balance check, active seat count vs limit |
| **Resumes & Candidate Documents** | File Storage (`/app/data/storage`, `UserDocument`) & PostgreSQL (`user_documents`) | User / Candidate (`modules.user`) | **CRITICAL** | Durable Binary Files & Metadata | Compressed tar/zip archive + database metadata dump | SHA-256 file checksum verification against `user_documents.file_checksum` |
| **Company Verification Evidence** | File Storage (`/app/data/storage/verification`) & PostgreSQL (`verification_documents`) | Company (`modules.company`) | **HIGH** | Durable Binary Files & Metadata | Synchronized file backup + database dump | Storage reference existence check, malware scan status check |
| **Redis Cache & Rate Limits** | Redis in-memory key-value store | Shared Infrastructure (`config.redis`) | **MEDIUM** | Ephemeral / Derived Cache | Rebuilt dynamically on restart; optional RDB snapshot | Eviction policy check, key namespace validation |
| **Kafka Domain Event Topics** | Apache Kafka broker logs & Zookeeper / KRaft | Event Streaming (`common.kafka`) | **HIGH** | Message Bus / Event Log | Offset commit checkpoints & event retention (7 days) | Consumer lag monitoring, schema registry compatibility |
| **Search Indexes** | Elasticsearch / PostgreSQL FTS | Search (`modules.search`) | **LOW** | Derived Index | Zero backup required; rebuilt from PostgreSQL jobs/candidate tables | Total document count parity between database and index |
| **Audit Logs & Security Events** | PostgreSQL (`audit_logs`, `security_events`) | Governance (`modules.superadmin`) | **HIGH** | Durable Compliance Log | Append-only database snapshot & cold storage export | Sequence continuity check, hash-chain tamper detection |
| **Application Configuration** | Git Repository & Kubernetes ConfigMaps (`hirrapp-backend-config`) | Platform / DevOps | **CRITICAL** | Configuration as Code | Version-controlled in Git | Syntax validation, linting, Kustomize dry-run |
| **Secrets & Encryption Keys** | Kubernetes Secrets / HashiCorp Vault / Cloud KMS | Security / Platform | **CRITICAL** | Secrets & Credentials | Encrypted key escrow / Vault snapshot | Secret existence check, non-empty secret key references |

---

## 3. Data Classification Summary

1. **Authoritative Durable Data (PostgreSQL & Document Storage)**:
   - Must be preserved with zero tolerance for unrecorded state loss.
   - Requires daily full backups, WAL archiving for point-in-time recovery, and cryptographic SHA-256 manifests.
2. **Derived Data (Elasticsearch Indexes, Recommendation Caches)**:
   - Does not require heavy backup infrastructure.
   - Can be rebuilt deterministically from authoritative PostgreSQL database tables.
3. **Ephemeral State (Redis Caches, Rate Limiting Buckets, Session Tokens)**:
   - Recreated dynamically upon system boot or user authentication.
4. **Configuration & Secrets (Kubernetes ConfigMaps, Secrets, Git)**:
   - Managed via GitOps and Kubernetes Secret templates; restored via automated deployment pipelines.
