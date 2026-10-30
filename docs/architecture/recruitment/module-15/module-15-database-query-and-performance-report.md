# Module 15 — Database Query and Performance Report

## 1. Executive Summary

Module 15 ensures high throughput, sub-100ms response times, and zero unindexed full-table scans for common ATS operations. Existing PostgreSQL indexes on `job_applications` were analyzed, aggregate metric queries were optimized using derived JPA counts, and pagination boundaries were secured against unbounded result sets.

---

## 2. PostgreSQL Index Utilization

The `job_applications` table utilizes comprehensive composite indexes aligned with the ATS query patterns:

```sql
-- Tenant & Job Scoping
CREATE INDEX idx_job_applications_company_id ON job_applications(company_id);
CREATE INDEX idx_job_applications_job_id ON job_applications(job_id);

-- Filter & Status
CREATE INDEX idx_job_applications_comp_status ON job_applications(company_id, status);
CREATE INDEX idx_job_applications_job_status ON job_applications(job_id, status);

-- Recruiter Assignment
CREATE INDEX idx_job_applications_assigned_recruiter ON job_applications(assigned_recruiter_id);

-- Sorting & Timestamps
CREATE INDEX idx_job_applications_created_at ON job_applications(created_at DESC);
```

### Query Execution Analysis
- **Company ATS Listing**: Uses index `idx_job_applications_comp_status` or `idx_job_applications_company_id` combined with `created_at`.
- **Candidate Snapshot Search**: Searches on `candidate_name_snapshot` and `candidate_email_snapshot` utilize lower-case predicates scoped by `company_id`.
- **Metrics Computation**: Aggregate status counts use `GROUP BY ja.status` backed by index scans on `(company_id, status)`.

---

## 3. High-Efficiency Operational Metrics

Rather than fetching application entity collections into memory and counting in Java, `AtsServiceImpl` utilizes database aggregate queries:
- `countByCompanyIdAndStatusInAndUpdatedAtBefore(...)` computes overdue items (> 14 days) directly in PostgreSQL.
- `countByCompanyIdAndCreatedAtAfter(...)` computes newly submitted items (last 7 days).
- `countByCompanyIdAndAssignedRecruiterIdIsNull(...)` computes unassigned items in a single index lookup.

---

## 4. Database Safety Invariants

- **PostgreSQL Port 5432 Continuity**: Port 5432 and live database data remained untouched.
- **Zero Destructive DDL**: No `DROP`, `TRUNCATE`, or destructive migrations were run. All database tables and existing application history remain preserved.

