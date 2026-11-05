# HirrApp Database Migration Governance Specification

## 1. Migration Governance Framework

Database schema evolution across the HirrApp platform is governed by strict versioning, ordering, immutability, and backward-compatibility rules.

```
src/main/resources/
├── schema.sql                                    <-- Baseline Reference Schema (446KB)
└── db/
    └── manual/                                   <-- 67 Monotonic Versioned Migrations
        ├── V19_1__verification_bulk_actions.sql
        ├── V20_1__verification_sla_and_escalation.sql
        ├── ...
        ├── V73_1__module_38_performance_indexing_and_tuning.sql
        └── V74_1__cumulative_job_application_submission_ledger.sql
```

---

## 2. Migration Authoring Standards

### A. File Naming Convention
All migration scripts must strictly adhere to the Flyway versioned file format:
```
V{MajorVersion}_{MinorVersion}__{DescriptionInSnakeCase}.sql
```
- **Prefix:** `V` (Versioned migration)
- **Version Number:** `{MajorVersion}_{MinorVersion}` (e.g., `V63_1`, `V63_2`)
- **Separator:** Exactly two underscores `__`
- **Description:** Meaningful, concise description of the change in snake_case (e.g. `transactional_outbox_and_inbox_hardening`)
- **Extension:** `.sql`

### B. Strict Monotonicity & Uniqueness
- Migration major and minor versions must be strictly monotonic.
- Zero duplicate version keys are permitted.
- New migrations must be assigned the next sequential module/sequence number (e.g., following `V74_1`, the next migration must be `V75_1`).

### C. Absolute Prohibition of Destructive DDL
To guarantee zero data loss during zero-downtime rolling upgrades:
- **`DROP TABLE` is strictly prohibited.**
- **`DROP COLUMN` is strictly prohibited.**
- **`TRUNCATE` is strictly prohibited.**
- Schema evolution must follow the **Expand and Contract pattern**:
  1. *Expand Phase:* Add new columns/tables with permissive defaults or nullable constraints (`ADD COLUMN IF NOT EXISTS`).
  2. *Dual-Write Phase:* Applications write to both legacy and new representations.
  3. *Backfill Phase:* Migrate historic data via background batch jobs.
  4. *Contract Phase:* Deprecate legacy column access in application code.

### D. Idempotency Invariants
Every statement must be safely re-executable without failing:
- Use `CREATE TABLE IF NOT EXISTS ...`
- Use `CREATE INDEX IF NOT EXISTS ...`
- Use `ALTER TABLE ... ADD COLUMN IF NOT EXISTS ...`

---

## 3. ORM Runtime & Production Settings

In production deployments, the application must never attempt automatic DDL mutations at startup.

### Configuration in `application-prod.yaml`:
```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
  sql:
    init:
      mode: never
```

### Safety Guarantees:
1. `hibernate.ddl-auto: validate`: Validates that the existing database schema contains all required entities, tables, and columns matching the JPA mappings. If a discrepancy exists, the application fails to start immediately rather than mutating columns or dropping constraints.
2. `sql.init.mode: never`: Disables automatic execution of `schema.sql` at production boot time. Schema upgrades must be applied via controlled CI/CD migration runners before new application pods are routed traffic.

---

## 4. Rollback & Forward-Fix Protocol

In modern distributed microservices and continuous deployment architectures, traditional rollback scripts (`U__undo.sql`) carry severe operational risks (e.g. dropping columns that contain transactions written during the deployment window).

### HirrApp Forward-Fix Policy:
1. **Never Drop Live Columns on Reversion:** If a deployment must be rolled back, the previous application version will continue to run safely because the migration only *expanded* the schema (`ADD COLUMN IF NOT EXISTS`).
2. **Forward-Fix Remediation:** If a schema mistake is discovered:
   - Do NOT edit or overwrite existing applied migration scripts (applied migrations are immutable).
   - Author a new sequential migration (e.g., `V75_1__fix_column_constraint.sql`) that applies the correction forward.
3. **Emergency Index Removal:** Only index creation may be dropped if it introduces severe database lock contention:
   ```sql
   DROP INDEX CONCURRENTLY IF EXISTS idx_emergency_remediation;
   ```

---

## 5. Automated Verification & Guardrails

The migration governance rules are continuously verified by [DatabaseMigrationGovernanceTest.java](file:///src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java) and [DatabaseOwnershipGuardrailTest.java](file:///src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java):

```java
// Verifies zero destructive statements in all manual migrations
Matcher matcher = DESTRUCTIVE_PATTERN.matcher(strippedLine);
assertFalse(matcher.find(), "Destructive operation found in " + filename);
```
- **Exit Code:** 0
- **Pass Rate:** 100% across all 67 migration files.
