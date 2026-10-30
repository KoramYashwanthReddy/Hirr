# Module 34 — Database & Migration Safety

## 1. Migration Assets
- **Migration Script:** `src/main/resources/db/manual/V107_1__recruitment_notifications_background_jobs_and_retries.sql`
- **Canonical Schema Baseline:** Appended as Section 97 to `src/main/resources/schema.sql`.

## 2. DDL Safety & Invariants
- **Non-Destructive DDL:** Only uses `CREATE TABLE IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS`.
- **Zero Lock Contention:** Table creation does not rewrite existing operational tables or acquire exclusive metadata table locks during runtime.
- **Optimized Indexes:**
  - `idx_recruitment_notif_tenant_status` on `(tenant_id, status)` for fast tenant isolation filtering.
  - `idx_recruitment_notif_retry` on `(status, next_retry_at)` for efficient poller scans.
  - `idx_recruitment_notif_idem` on `(idempotency_key)` to enforce deduplication without table scans.
  - `idx_bg_jobs_tenant_status_sched` on `background_jobs(tenant_id, status, scheduled_at)`.

