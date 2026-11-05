# HUSP Module 52 — Authoritative Data Backup Review

## 1. Relational Authority Review

In the HirrApp Unified Search Platform (HUSP), **PostgreSQL is the single authoritative source of truth**. Search indexes in OpenSearch, caching layers in Redis, and intermediate messages in Kafka are entirely derivative and downstream.

### Authoritative Entity Inventory
- `candidates`: Primary demographic, contact, status, and profile information.
- `candidate_resumes`: Candidate CV text, parsed skills, work histories, educational credentials.
- `jobs`: Requisitions, descriptions, salary ranges, department assignments, status flags.
- `companies`: Organizational profiles, industry tags, domain associations.
- `search_tombstones`: Legally binding audit records of requested data erasures (GDPR / CCPA).

---

## 2. PostgreSQL Backup & Point-in-Time Recovery (PITR)

### Backup Mechanisms
1. **Continuous WAL Archiving**: Write-Ahead Logging (WAL) files are continuously shipped to immutable cloud storage (e.g., AWS S3 with Object Lock or Google Cloud Storage with Bucket Lock).
2. **Periodic Physical Base Backups**: Automated daily full snapshots (`pg_basebackup` or managed RDS/Cloud SQL snapshots).
3. **Point-in-Time Recovery (PITR)**: Enables rolling the relational database back to any arbitrary microsecond preceding a disaster (e.g., malicious drop table or schema corruption).

### Database Recovery Sequence & Search Implication

```
  [ Disaster Occurs: DB Corrupted ]
                 |
                 v
  [ Restore PostgreSQL via PITR to Time T_recovery ]
                 |
                 v
  [ OpenSearch Index is Now Out-of-Sync with Restored DB! ]
                 |
  +--------------+---------------+
  |                              |
  v                              v
[ Danger: Stale OS Records ]   [ HUSP Module 52 DR Execution ]
* OS has data past T_recovery   * Mark OpenSearch indices as DESYNCHRONIZED
* Phantom records appear        * Initiate SearchDisasterRecoveryService
                                * Rebuild index strictly from Restored PostgreSQL
                                * Suppress active tombstones
                                * Pre-cutover consistency gate verification
                                * Atomic alias cutover
```

---

## 3. The "Time Travel" Synchronization Hazard

When PostgreSQL is restored to an earlier timestamp `T_recovery`:
1. Any record created after `T_recovery` is obliterated in PostgreSQL.
2. If OpenSearch is not re-synchronized, OpenSearch will continue returning records that no longer exist in the authoritative database (phantom candidates, phantom jobs).
3. When users attempt to view or edit these phantom records, the backend throws 404 EntityNotFound or data corruption exceptions.

**Rule of Recovery Enforcement**:
Whenever an authoritative PostgreSQL restoration is performed, all HUSP search indices **MUST** be declared invalid and marked for full projection reconstruction via `SearchDisasterRecoveryService.executeRecoveryPlan()`.

