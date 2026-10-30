# Read-Model Optimization and Denormalization

## 1. Problem Statement

Executing multi-table analytical joins across `job_applications`, `interviews`, `interview_evaluations`, and `job_offers` for high-volume enterprise tenants results in:
- High CPU utilization and memory contention on PostgreSQL OLTP primaries.
- Buffer cache eviction impacting live candidate application submissions.
- Slow dashboard response times ($> 500\text{ ms}$).

## 2. Denormalized Daily Metrics Read Model

Module 35 introduces `recruitment_analytics_daily_metrics` as a dedicated materialized read-model table:

```sql
CREATE TABLE IF NOT EXISTS recruitment_analytics_daily_metrics (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    metric_date DATE NOT NULL,
    applications_received INT NOT NULL DEFAULT 0,
    screenings_completed INT NOT NULL DEFAULT 0,
    interviews_scheduled INT NOT NULL DEFAULT 0,
    interviews_completed INT NOT NULL DEFAULT 0,
    interviews_cancelled INT NOT NULL DEFAULT 0,
    offers_generated INT NOT NULL DEFAULT 0,
    offers_delivered INT NOT NULL DEFAULT 0,
    offers_accepted INT NOT NULL DEFAULT 0,
    offers_rejected INT NOT NULL DEFAULT 0,
    offers_expired INT NOT NULL DEFAULT 0,
    hires_confirmed INT NOT NULL DEFAULT 0,
    rejections_issued INT NOT NULL DEFAULT 0,
    withdrawals_recorded INT NOT NULL DEFAULT 0,
    avg_time_to_interview_hours NUMERIC(10, 2) DEFAULT 0.00,
    avg_time_to_offer_hours NUMERIC(10, 2) DEFAULT 0.00,
    avg_time_to_hire_hours NUMERIC(10, 2) DEFAULT 0.00,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_recruitment_daily_company_date UNIQUE (company_id, metric_date)
);
```

## 3. Query Characteristics

- Fetching a 30-day, 90-day, or 12-month funnel trend requires scanning at most 30 to 365 lightweight index-backed rows.
- Query latency is reduced from $\sim 350\text{ ms}$ to $< 5\text{ ms}$.

