# Module 51 — Database & Migration Report

## 1. Schema Migration Summary

Migration script: `src/main/resources/db/manual/V115_1__candidate_application_priority_follow_up_and_deadline_planner.sql`
Live Database: PostgreSQL `HyrrApp` on `localhost:5432`.
Integration: All statements added to `src/main/resources/schema.sql` separated with `^^^`.

---

## 2. DDL Table Definitions

### Table 1: `candidate_application_priorities`
Stores candidate-specific application priority classification, target decision deadline, and confidential notes.
```sql
CREATE TABLE IF NOT EXISTS candidate_application_priorities (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    job_application_id BIGINT NOT NULL,
    priority_level VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    target_decision_deadline TIMESTAMPTZ,
    personal_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cand_app_priority UNIQUE (candidate_user_id, job_application_id),
    CONSTRAINT fk_cap_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cap_application FOREIGN KEY (job_application_id) REFERENCES job_applications(id) ON DELETE CASCADE
);
```

### Table 2: `candidate_planner_tasks`
Tracks candidate follow-up items, prep milestones, assessment deadlines, and offer reviews.
```sql
CREATE TABLE IF NOT EXISTS candidate_planner_tasks (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    job_application_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    due_at TIMESTAMPTZ,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cpt_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cpt_application FOREIGN KEY (job_application_id) REFERENCES job_applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_cpt_interview FOREIGN KEY (interview_id) REFERENCES interview_schedules(id) ON DELETE SET NULL
);
```

### Table 3: `candidate_planner_reminders`
Holds queued notification dispatch items for candidate deadlines.
```sql
CREATE TABLE IF NOT EXISTS candidate_planner_reminders (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    remind_at TIMESTAMPTZ NOT NULL,
    reminder_type VARCHAR(32) NOT NULL DEFAULT 'IN_APP',
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    error_message TEXT,
    dispatched_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cpr_task FOREIGN KEY (task_id) REFERENCES candidate_planner_tasks(id) ON DELETE CASCADE,
    CONSTRAINT fk_cpr_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE
);
```

---

## 3. High-Performance Indices

- `idx_cap_candidate`: `candidate_application_priorities(candidate_user_id)`
- `idx_cap_application`: `candidate_application_priorities(job_application_id)`
- `idx_cpt_candidate_status`: `candidate_planner_tasks(candidate_user_id, completed, due_at)`
- `idx_cpt_application`: `candidate_planner_tasks(job_application_id)`
- `idx_cpt_interview`: `candidate_planner_tasks(interview_id)`
- `idx_cpr_pending`: `candidate_planner_reminders(status, remind_at)`
- `idx_cpr_candidate`: `candidate_planner_reminders(candidate_user_id)`
- `idx_cpr_task`: `candidate_planner_reminders(task_id)`

---

## 4. Verification Evidence
Migration `V115_1` was executed directly against `HyrrApp` with exit code 0:
```
CREATE TABLE
CREATE INDEX
CREATE INDEX
COMMENT
CREATE TABLE
CREATE INDEX
CREATE INDEX
CREATE INDEX
COMMENT
CREATE TABLE
CREATE INDEX
CREATE INDEX
CREATE INDEX
COMMENT
```
All tables, constraints, foreign keys, and indices are verified in place.

