# Module 51 — Index Versioning and Migration Design (Scope A)

## 1. Overview and Purpose

This document defines the naming conventions, schema evolution models, lifecycle state transitions, and migration plan structures governing search index migrations in HirrApp Unified Search Platform (HUSP).

---

## 2. Canonical Index Naming Conventions

All OpenSearch indices managed by HUSP follow a strict, predictable naming taxonomy:

| Managed Family | Code | Physical Index (v1) | Physical Index (v2) | Read Alias | Write Alias |
|---|---|---|---|---|---|
| **CANDIDATE** | `candidate` | `hirrapp_candidates_v1` | `hirrapp_candidates_v2` | `hirrapp_candidates_read` | `hirrapp_candidates_write` |
| **JOB** | `job` | `hirrapp_jobs_v1` | `hirrapp_jobs_v2` | `hirrapp_jobs_read` | `hirrapp_jobs_write` |
| **COMPANY** | `company` | `hirrapp_companies_v1` | `hirrapp_companies_v2` | `hirrapp_companies_read` | `hirrapp_companies_write` |
| **DOCUMENT** | `document` | `hirrapp_documents_v1` | `hirrapp_documents_v2` | `hirrapp_documents_read` | `hirrapp_documents_write` |

### Physical Index Formatting Rules:
- Format: `hirrapp_<pluralized_domain>_v<version_number>`
- Versioning is monotonically increasing (v1 -> v2 -> v3).
- Aliases remain invariant over time (`hirrapp_<pluralized_domain>_read`, `hirrapp_<pluralized_domain>_write`).
- The application runtime (search retrieval, faceting, autocomplete) always references the canonical read alias, never the physical index directly.

---

## 3. Migration Plan State Machine

Each index migration is represented by an explicit, auditable `SearchIndexMigrationPlan` governed by `SearchIndexMigrationStatus`:

```
   +-------------+
   |   PLANNED   |
   +------+------+
          |
          v
+---------------------+
| TARGET_PROVISIONING |
+---------+-----------+
          |
          v
+--------------------+
| TARGET_PROVISIONED |
+---------+----------+
          |
          v
   +--------------+
   | BACKFILLING  |
   +------+-------+
          |
          v
   +--------------+
   |  BACKFILLED  |
   +------+-------+
          |
          v
   +--------------+
   |  VERIFYING   |
   +------+-------+
          |
          +-----------------------+
          | (Gate Passed)         | (Gate Failed)
          v                       v
   +--------------+        +--------------+
   |   VERIFIED   |        |    FAILED    |
   +------+-------+        +--------------+
          |
          v
+---------------------+
| CUTOVER_IN_PROGRESS |
+---------+-----------+
          |
          +-----------------------+
          |                       |
          v                       v
   +--------------+        +--------------+
   |  COMPLETED   |        | ROLLED_BACK  |
   +--------------+        +--------------+
```

---

## 4. Canonical Registry Synchronization

When an index migration progresses through cutover or rollback:
1. `CanonicalIndexRegistry.updateActiveIndex(family, targetPhysicalIndex, targetSchemaVersion, reason)` updates the active physical pointer and schema version in memory.
2. During the `MIGRATING` phase, read operations continue without interruption because `IndexLifecycleState.isReadPermitted()` permits `MIGRATING`.
3. Following cutover or rollback, the lifecycle state is confirmed as `IndexLifecycleState.ACTIVE`.

