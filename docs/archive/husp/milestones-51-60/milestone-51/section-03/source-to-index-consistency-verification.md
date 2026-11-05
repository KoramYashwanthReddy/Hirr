# Module 51 — Source-to-Index Consistency Verification (Scope F)

## 1. Overview and Pre-Cutover Verification

Before cutover can take place, HUSP executes rigorous consistency verification between the authoritative PostgreSQL source database and the replacement OpenSearch index (`v2`).

---

## 2. Verification Protocol

The verification engine in `SearchIndexMigrationService.verifyConsistency(migrationId, maxDiscrepancyPercentage)` checks:
1. **Total Document Count Parity**:
   - Compares total eligible records in PostgreSQL (`repository.count()`) against document count in the replacement index (`client.count(c -> c.index(targetIndex)).count()`).
2. **Discrepancy Calculation**:
   - `discrepancyCount = |sourceRecordCount - targetIndexedCount|`
   - `discrepancyPercentage = (discrepancyCount / sourceRecordCount) * 100.0`
3. **Threshold Enforcement**:
   - By default, `maxDiscrepancyPercentage = 0.0%` (zero tolerance).
   - If `discrepancyCount <= allowedDiscrepancy`, the gate passes (`passed = true`), and the migration status advances to `VERIFIED`.
   - If `discrepancyCount > allowedDiscrepancy`, the gate fails (`passed = false`), the migration status is marked `FAILED`, and discrepancies are recorded in `SearchIndexConsistencyReport`.

---

## 3. Discrepancy Reconciliation

If discrepancy is detected:
- The operator inspects the report details via `POST /api/v1/search/admin/migration/verify`.
- Common causes: concurrent outbox events not yet consumed, soft-deleted records excluded by extractor rules, or transient indexing failures.
- The operator can run incremental reconciliation or resume backfill before re-evaluating the consistency gate.

