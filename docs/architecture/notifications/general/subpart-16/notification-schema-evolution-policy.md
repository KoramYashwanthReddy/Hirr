# Notification Schema Evolution and Expand-and-Contract Migration Policy

## 1. Zero-Downtime Expand-and-Contract Migration Pattern

To ensure seamless continuous deployment and rolling updates across multiple application replicas and background workers, all database schema modifications must adhere to the 4-stage Expand-and-Contract pattern:

```
[Phase A: Expand]
- Add new nullable columns or compatible tables via Flyway migrations.
- Old application instances continue reading/writing old columns.
- New application instances read/write new columns with fallback.
- ZERO destructive operations (no DROP COLUMN, no RENAME COLUMN, no immediate NOT NULL).
                            |
                            v
[Phase B: Dual-Write & Backfill]
- New application code writes to both old and new columns if dual-read is required.
- Asynchronous batch jobs backfill existing historical records in bounded transactions.
- Data integrity checkpoints verify completeness and accuracy.
                            |
                            v
[Phase C: Cutover]
- All application instances and workers run new code reading strictly from new schema.
- Old code is fully retired from all environments.
                            |
                            v
[Phase D: Contract]
- In a distinct subsequent release, drop deprecated legacy columns or constraints.
- Run vacuum and index cleanup safely.
```

---

## 2. PostgreSQL Safety and Constraint Guidelines

1. **Adding Columns:**
   * New columns must be added as `NULL` or with constant defaults (`DEFAULT <constant>`), which PostgreSQL 11+ executes instantly without table rewrites (`metadata-only change`).
   * Never execute `ALTER TABLE ... ADD COLUMN ... NOT NULL` without a default on populated production tables.
2. **Adding Indexes:**
   * In production PostgreSQL, large indexes must be created using `CREATE INDEX CONCURRENTLY` to avoid blocking read and write operations.
   * In Flyway migrations supporting transactions, non-concurrent indexes are bounded by strict lock timeouts (`SET lock_timeout = '5s'`).
3. **Foreign Keys:**
   * Use `NOT VALID` when creating foreign keys on large existing tables, followed by a separate `VALIDATE CONSTRAINT` command to prevent prolonged table locks.
4. **Enum Evolution:**
   * In Java, declare new enum values at the end of enum definitions and map database enums as `VARCHAR(60)` rather than native PostgreSQL enum types to prevent blocking `ALTER TYPE` DDL locks.

---

## 3. Schema Drift Prevention and Verification

* **Automated Flyway Validation:** Flyway validates checksums of all executed migration scripts on application startup (`flyway.validate-on-migrate: true`).
* **Entity-to-Schema Integrity:** Hibernate's `ddl-auto` is set to `validate` in production, ensuring any mismatch between JPA entities and database schema halts deployment before traffic arrives.
* **Migration Checkpoints:** Database table `notification_migration_checkpoints` records executed migration scripts, execution duration, and post-migration data integrity verification results.

