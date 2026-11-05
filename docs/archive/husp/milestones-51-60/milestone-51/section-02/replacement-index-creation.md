# Module 51 — Replacement Index Creation (Scope B)

## 1. Overview and Purpose

This document details the mechanics of creating replacement indices (`v2`, `v3`, etc.) on OpenSearch alongside active production indices (`v1`).

---

## 2. Non-Destructive Provisioning Invariant

A fundamental principle of HUSP index reliability is non-destructive evolution:
- The replacement physical index (e.g. `hirrapp_jobs_v2`) is created with the updated schema mappings and index settings.
- The active read alias (`hirrapp_jobs_read`) and write alias (`hirrapp_jobs_write`) are **NOT** attached during provisioning.
- As a result, the replacement index is created in complete isolation from live production search retrieval and outbox event ingestion.

---

## 3. Schema & Mapping Inheritance

During replacement index provisioning in `SearchIndexMigrationService.provisionTargetIndex(migrationId)`:
1. The service checks if the target physical index already exists via `client.indices().exists(...)`.
2. The index settings (shards, replicas, custom analyzers) and mappings are loaded from the canonical index definition (`JobIndexDefinition`, `CandidateIndexDefinition`, `CompanyIndexDefinition`, `DocumentIndexDefinition`) or a custom schema override.
3. Strict dynamic mapping (`dynamic: strict`) is enforced to prevent unmapped fields or schema corruption.
4. The OpenSearch client creates the physical index without alias assignments:
   ```java
   client.indices().create(c -> {
       c.index(targetIndex);
       if (settings != null) c.settings(settings);
       if (mappings != null) c.mappings(mappings);
       return c;
   });
   ```

---

## 4. Resource Allocation and Cluster Capacity

- **Primary Shards**: Default 1 (scalable based on volume).
- **Replica Shards**: Initialized to 0 during bulk backfill to maximize indexing throughput; increased to 1 post-backfill before cutover.
- **Refresh Interval**: Set to `-1` (disabled) or `30s` during bulk historical backfill to avoid unnecessary merge overhead.

