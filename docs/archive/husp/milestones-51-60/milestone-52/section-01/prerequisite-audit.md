# HUSP Module 52 — Prerequisite Audit & Architectural Inventory

## 1. Executive Summary & Audit Scope

Module 52 establishes the Disaster Recovery (DR), Business Continuity (BC), and Search Index Reconstruction framework for the Hirr Unified Search Platform (HUSP). As a prerequisite to implementing disaster recovery orchestration, this audit validates the operational assumptions, storage tiers, state stores, and dependency contracts established across Modules 1 through 51.

The foundational tenet of HUSP recovery is:
**PostgreSQL is the sole authoritative source of truth. OpenSearch clusters and indices are derived, transient projections. Redis is an ephemeral performance tier. Apache Kafka is an event distribution pipeline.**

Any disaster recovery strategy that treats OpenSearch as an authoritative primary store is fundamentally invalid. Under disaster scenarios, the authoritative state of candidates, jobs, applications, and tenant boundaries resides exclusively in relational schemas and PostgreSQL transaction logs.

---

## 2. Storage Tier Classification & Recovery Semantics

| Storage Tier | Technology | Authoritative Status | RPO Target Class | RTO Recovery Semantics | Durability Mechanism |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Relational Store** | PostgreSQL 16 | **Authoritative Primary** | Sub-minute (WAL / Continuous Archiving) | RTO-1 (High Priority Service Restoral) | Synchronous commit, WAL archiving, managed point-in-time recovery (PITR) |
| **Search Projections** | OpenSearch 2.11+ | **Derived Disposable** | RPO tied to PostgreSQL CDC checkpoint | RTO-2 (Reconstructable via Batch Pipeline) | Snapshots (S3/GCS repository), Re-indexing from PostgreSQL projections |
| **Cache Tier** | Redis Cluster 7.x | **Disposable Ephemeral** | RPO = N/A (Total loss tolerated) | Instant (Re-warming or lazy-loading) | Eviction on cutover, cache-aside pattern |
| **Message Streaming** | Apache Kafka 3.x | **Event Transport Pipeline** | Offset checkpointing (Retention-based) | RTO-2 (Consumer offset rewind) | Replicated partition logs, durable topic configuration |

---

## 3. Review of Upstream Module Contracts

### Modules 1–10: Core Architecture, Multi-Tenancy & Index Registries
- **Index Registry (`SearchIndexRegistry`)**: Maintains in-memory and persisted metadata for index families (`CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`), tracking alias pointers (`hirrapp_candidates_search`), active physical indices (`hirrapp_candidates_v1`), and lifecycle states (`PLANNED`, `PROVISIONING`, `ACTIVE`, `DEPRECATED`, `FAILED`).
- **Multi-Tenant Isolation**: Every document is strictly keyed by `tenantId`. Recovery processes must never mix tenant contexts or permit cross-tenant data bleed.

### Modules 11–20: Data Ingestion, Change Data Capture (CDC) & Projections
- **Projection Envelopes**: Structured JSON documents emitted by domain change listeners containing entity payload, tenant identifier, version timestamps, and security tags.
- **Backfill Orchestrator (`SearchBackfillOrchestrator`)**: Iterates through authoritative relational repositories (`CandidateRepository`, `JobRepository`, `CompanyRepository`), constructs search projection envelopes, and feeds bulk indexers (`SearchBatchIndexer`).

### Modules 21–30: Security, Redaction & Access Control
- **Security Redaction**: RBAC/ABAC filters ensure sensitive fields (e.g., compensation, candidate contact details, diversity metrics) are masked or filtered based on the calling principal's permissions. Disaster recovery cutover must never leak unredacted documents into public aliases.

### Modules 31–43: Cache Invalidation & Event Processing
- **Dual-Tier Caching (`SearchCacheService`)**: Local in-process Guava cache + distributed Redis cache. When an index recovery or cutover occurs, both tiers must be completely and atomically purged to prevent serving stale or resurrected records.

### Modules 44: Search Security, Privacy, and Data Deletion
- **Anti-Resurrection Tombstones (`SearchTombstoneRepository`)**: GDPR / CCPA right-to-be-forgotten compliance requires that deleted records possess durable tombstones (`SearchTombstone`). Recovery procedures (both snapshot restore and PostgreSQL backfill) must actively suppress any entity marked by an active tombstone.

### Modules 45–51: Observability, Resilience, and Zero-Downtime Migration
- **Zero-Downtime Index Migration (`SearchIndexMigrationService`)**: Established dual-write routing, shadow indexing, consistency verification gates, and alias swapping. Module 52 reuses the pre-cutover consistency verification logic and extends it to disaster scenarios.

---

## 4. Disaster Recovery Audit Findings

1. **Snapshot Limitations**: OpenSearch snapshot restoration alone is insufficient for recovery because a restored snapshot reflects an arbitrary historical point in time. Records deleted or modified in PostgreSQL after the snapshot was created will be resurrected or corrupted if cut directly to production.
2. **Pre-Cutover Consistency Gates**: Aliases must never be pointed to a newly restored or rebuilt index without automated verification against authoritative PostgreSQL counts and tombstone status.
3. **Business Continuity Fallback**: When the OpenSearch cluster suffers a prolonged infrastructure outage, search queries must gracefully degrade to database-backed projection search (`LocalProjectionSearchEngine`) rather than throwing raw 500 errors to end users.
4. **Audit Governance**: All recovery operations (plan creation, preflight checks, index reconstruction, cutover, rollback) must be restricted to `ROLE_ADMIN` / `ROLE_SUPERADMIN` and produce immutable audit logs without leaking PII or credentials.

