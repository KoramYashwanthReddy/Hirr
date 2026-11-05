# Module 51 — Migration State and Operational Observability (Scope K)

## 1. Overview and Monitoring Telemetry

Index migration observability enables SRE and DevOps teams to track migration progress, monitor indexing throughput, detect backlog growth, and audit all cutover/rollback events.

---

## 2. Admin REST API Surface

| Method | Endpoint | Description | Auth Requirement |
|---|---|---|---|
| `POST` | `/api/v1/search/admin/migration/plan` | Initializes a structured migration plan | `ADMIN`, `SUPERADMIN` |
| `POST` | `/api/v1/search/admin/migration/provision` | Provisions target replacement index | `ADMIN`, `SUPERADMIN` |
| `POST` | `/api/v1/search/admin/migration/backfill` | Starts keyset historical backfill | `ADMIN`, `SUPERADMIN` |
| `POST` | `/api/v1/search/admin/migration/verify` | Runs source-to-index consistency verification | `ADMIN`, `SUPERADMIN` |
| `POST` | `/api/v1/search/admin/migration/cutover` | Executes zero-downtime atomic cutover | `ADMIN`, `SUPERADMIN` |
| `POST` | `/api/v1/search/admin/migration/rollback` | Executes emergency alias rollback | `ADMIN`, `SUPERADMIN` |
| `POST` | `/api/v1/search/admin/migration/execute` | Executes end-to-end automated pipeline | `ADMIN`, `SUPERADMIN` |
| `GET` | `/api/v1/search/admin/migration/status/{id}` | Inspects status and metrics of a migration | `ADMIN`, `SUPERADMIN` |
| `GET` | `/api/v1/search/admin/migration/plans` | Lists all active and historical migration plans | `ADMIN`, `SUPERADMIN` |

---

## 3. Micrometer Metrics and Alarms

The migration pipeline publishes key metrics to Prometheus / Micrometer:

- `hyrrapp.search.migration.plans.total{status, family}`: Total migration plans by terminal state.
- `hyrrapp.search.migration.duration.seconds{family}`: End-to-end migration execution duration.
- `hyrrapp.search.migration.backfill.indexed.total{family}`: Documents bulk-indexed into replacement indices.
- `hyrrapp.search.migration.consistency.discrepancy.count{family}`: Detected document count discrepancies.
- `hyrrapp.search.migration.cutover.duration.millis`: Latency of atomic alias swap transaction.

### Critical Alert Thresholds:
- **Alert**: `SearchIndexMigrationFailed`
  - Trigger: Migration enters `FAILED` state.
  - Severity: `Warning`.
- **Alert**: `SearchIndexCutoverGateBlocked`
  - Trigger: Consistency verification fails pre-cutover.
  - Severity: `Warning`.
- **Alert**: `SearchIndexRollbackExecuted`
  - Trigger: Operator executes emergency rollback.
  - Severity: `High`.

