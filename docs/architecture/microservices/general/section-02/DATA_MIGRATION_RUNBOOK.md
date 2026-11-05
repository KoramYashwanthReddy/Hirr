# Data Migration Runbook

## Staged Zero-Downtime Data Migration, Dual-Write Bridges & Rollback Runbook

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  

---

### 1. Staged Execution Plan (Stages A to G)

1. **Stage A — Ownership Preparation:** Confirm authoritative single-writer service; sever JPA cascades and cross-domain entity joins; verify canonical scalar IDs.
2. **Stage B — Target Database Provisioning:** Create isolated logical database (`hyrrapp_{service}`) and dedicated application role (`hyrrapp_{service}_user`) with least privilege.
3. **Stage C — Schema Initialization:** Apply service-specific `schema.sql` via versioned migration tool.
4. **Stage D — Historical Data Backfill:** Copy historical records using idempotent batch scripts with pagination, preserving primary key IDs and audit timestamps.
5. **Stage E — Dual-Write / Event Replication:** Enable asynchronous event replication or outbox relay (Modules 18–21) to capture real-time changes.
6. **Stage F — Offline Reconciliation:** Run `DataReconciliationService` to compare row counts, checksums, and tenant isolation invariants between source and target datasets.
7. **Stage G — Traffic Cutover & Legacy Deprecation:** Shift API Gateway route traffic to extracted service. Deprecate monolith tables to read-only before final decommission.
