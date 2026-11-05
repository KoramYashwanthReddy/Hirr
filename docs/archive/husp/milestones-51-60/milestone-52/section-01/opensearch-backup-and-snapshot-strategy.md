# HUSP Module 52 — OpenSearch Backup and Snapshot Strategy

## 1. Snapshot Architecture

OpenSearch snapshots provide point-in-time image backups of index metadata, mapping configurations, lucene segments, and cluster state. In HUSP, snapshots are saved to external cloud storage repositories (e.g., S3-compatible object storage).

### Snapshot Repository Configuration
```json
PUT _snapshot/husp_backup_repository
{
  "type": "s3",
  "settings": {
    "bucket": "hirrapp-husp-snapshots",
    "base_path": "opensearch-backups",
    "region": "us-east-1",
    "compress": true,
    "server_side_encryption": true
  }
}
```

### Snapshot Schedule & Policy (SLM)
- **Hourly Incremental Snapshots**: Shipped every hour with retention for 7 days.
- **Daily Consolidated Snapshots**: Retained for 30 days.
- **Weekly Full Snapshots**: Retained for 90 days.

---

## 2. The Snapshot Restoration Danger: Why Snapshot Restore Alone is Insufficient

Restoring an OpenSearch snapshot directly into production is **hazardous** in a multi-tenant enterprise recruitment platform:

1. **Stale State Resurrection**:
   If an OpenSearch snapshot was taken at 02:00 UTC, and a candidate invoked their GDPR "Right to be Forgotten" at 03:00 UTC (and was deleted from PostgreSQL and marked in `SearchTombstone`), restoring the snapshot at 04:00 UTC will **resurrect the deleted candidate** into the search index.
2. **Missing Modifications**:
   Applications submitted, candidate statuses changed (e.g., HIRED, REJECTED), or new job postings created between 02:00 and 04:00 UTC will be absent from the restored snapshot.
3. **Ghost Tenant Bleed**:
   If an enterprise tenant closed their account or offboarded, a naive snapshot restoration may repopulate their organizational indices.

---

## 3. The Reconciled Snapshot Recovery Protocol

To safely utilize OpenSearch snapshots:

```
  +-------------------------------------------------------------+
  | 1. Snapshot Restored to Isolated Target Index               |
  |    (e.g., hirrapp_candidates_dr_restore_20261102)          |
  +-------------------------------------------------------------+
                               |
                               v
  +-------------------------------------------------------------+
  | 2. Tombstone Erasure Enforcement                            |
  |    Active SearchTombstones queried; all matching entities   |
  |    explicitly deleted from the restored index.              |
  +-------------------------------------------------------------+
                               |
                               v
  +-------------------------------------------------------------+
  | 3. CDC Gap Reconciliation                                   |
  |    PostgreSQL records updated since snapshot creation       |
  |    timestamp are replayed into the target index.           |
  +-------------------------------------------------------------+
                               |
                               v
  +-------------------------------------------------------------+
  | 4. Pre-Cutover Consistency Verification Gate                |
  |    Target index count vs. authoritative DB count checked.   |
  +-------------------------------------------------------------+
                               |
                               v
  +-------------------------------------------------------------+
  | 5. Atomic Alias Cutover (hirrapp_candidates_search -> Target)|
  +-------------------------------------------------------------+
```

---

## 4. Metadata Tracking (`SearchSnapshotMetadata`)

HUSP tracks all snapshot lifecycle events via `SearchSnapshotMetadata`:
- `snapshotId`: Unique snapshot identifier (e.g., `snap-20261102-candidates`).
- `repositoryName`: Target backup repository (`husp_backup_repository`).
- `indices`: Included index names.
- `state`: `SUCCESS`, `IN_PROGRESS`, `FAILED`, `CORRUPTED`.
- `createdAt` / `completedAt`: Timestamps.
- `totalShards` / `successfulShards`: Shard integrity telemetry.

