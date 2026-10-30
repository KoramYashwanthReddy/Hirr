# Database Schema & Migrations — Module 48

## 1. Migration Overview
- **Migration Script**: `src/main/resources/db/manual/V112_1__candidate_application_transparency_and_response_commitments.sql`
- **Domain**: `RECRUITMENT_APPLICATION_TRANSPARENCY`
- **Execution Nature**: Non-destructive, idempotent DDL (`CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`).

## 2. Table Definition: `application_response_commitments`

```sql
CREATE TABLE IF NOT EXISTS application_response_commitments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    created_by_user_id BIGINT,
    commitment_type VARCHAR(50) NOT NULL,
    expected_response_date TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'UPCOMING',
    candidate_explanation TEXT NOT NULL,
    revision_reason TEXT,
    previous_expected_date TIMESTAMP WITH TIME ZONE,
    revision_count INT NOT NULL DEFAULT 0,
    met_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_resp_commitments_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_resp_commitments_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);
```

## 3. Indexes & Performance Optimization
- `idx_app_resp_commit_app_id` ON `(application_id)`: Accelerates candidate application detail and drawer loading.
- `idx_app_resp_commit_comp_status` ON `(company_id, status)`: Enables instant recruiter dashboard filtering of pending, upcoming, or overdue commitments across open jobs.
- `idx_app_resp_commit_expected_date` ON `(expected_response_date)`: Facilitates automated SLA monitoring and scheduled overdue calculation jobs.
- `idx_app_resp_commit_app_created` ON `(application_id, created_at DESC)`: Rapid retrieval of active commitment and chronological revision history.

