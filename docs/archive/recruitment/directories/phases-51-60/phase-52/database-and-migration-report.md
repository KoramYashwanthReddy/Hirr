# Module 52 — Database & Migration Report

## 1. Schema Migration Summary

- Migration script: `src/main/resources/db/manual/V116_1__candidate_interview_prep_resource_library_and_practice_tracker.sql`
- Master Schema: Appended to `src/main/resources/schema.sql` with `^^^` statement delimiter.
- Target Database: PostgreSQL `HyrrApp` on `localhost:5432`.
- Execution: Non-destructive DDL statements (`CREATE TABLE IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`).

---

## 2. Table Specifications

### Table 1: `candidate_interview_prep_plans`
Stores candidate preparation plans, priorities, and status.
- `id`: BIGSERIAL PRIMARY KEY
- `candidate_user_id`: BIGINT NOT NULL (FK `users(id)` ON DELETE CASCADE)
- `job_application_id`: BIGINT (FK `job_applications(id)` ON DELETE SET NULL)
- `interview_id`: BIGINT (FK `interviews(id)` ON DELETE SET NULL)
- `title`: VARCHAR(255) NOT NULL
- `description`: TEXT
- `priority`: VARCHAR(32) NOT NULL DEFAULT 'NORMAL'
- `status`: VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS'
- `target_completion_date`: TIMESTAMPTZ
- `completed_at`: TIMESTAMPTZ
- `template_applied`: VARCHAR(128)
- `created_at`, `updated_at`: TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP

### Table 2: `candidate_interview_prep_checklist_items`
Tracks individual preparation milestones and equipment tasks.
- `id`: BIGSERIAL PRIMARY KEY
- `plan_id`: BIGINT NOT NULL (FK `candidate_interview_prep_plans(id)` ON DELETE CASCADE)
- `candidate_user_id`: BIGINT NOT NULL (FK `users(id)` ON DELETE CASCADE)
- `title`: VARCHAR(255) NOT NULL
- `description`: TEXT
- `category`: VARCHAR(64) NOT NULL DEFAULT 'GENERAL'
- `completed`: BOOLEAN NOT NULL DEFAULT FALSE
- `due_date`: TIMESTAMPTZ
- `display_order`: INT NOT NULL DEFAULT 0
- `completed_at`: TIMESTAMPTZ
- `created_at`, `updated_at`: TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP

### Table 3: `interview_prep_resources`
Curated articles, architecture blueprints, and checklist templates.
- `id`: BIGSERIAL PRIMARY KEY
- `title`: VARCHAR(255) NOT NULL
- `description`: TEXT
- `category`: VARCHAR(64) NOT NULL DEFAULT 'GENERAL'
- `resource_type`: VARCHAR(64) NOT NULL DEFAULT 'ARTICLE'
- `content_or_url`: TEXT NOT NULL
- `estimated_read_time_minutes`: INT DEFAULT 10
- `is_published`: BOOLEAN NOT NULL DEFAULT TRUE
- `is_featured`: BOOLEAN NOT NULL DEFAULT FALSE

### Table 4: `candidate_prep_resource_bookmarks`
Stores candidate bookmarks for quick resource access.
- `id`: BIGSERIAL PRIMARY KEY
- `candidate_user_id`: BIGINT NOT NULL (FK `users(id)` ON DELETE CASCADE)
- `resource_id`: BIGINT NOT NULL (FK `interview_prep_resources(id)` ON DELETE CASCADE)
- Constraint: `UNIQUE (candidate_user_id, resource_id)`

### Table 5: `candidate_interview_private_notes`
Stores private, confidential candidate notes.
- `id`: BIGSERIAL PRIMARY KEY
- `candidate_user_id`: BIGINT NOT NULL (FK `users(id)` ON DELETE CASCADE)
- `plan_id`: BIGINT (FK `candidate_interview_prep_plans(id)` ON DELETE CASCADE)
- `interview_id`: BIGINT (FK `interviews(id)` ON DELETE SET NULL)
- `job_application_id`: BIGINT (FK `job_applications(id)` ON DELETE SET NULL)
- `title`: VARCHAR(255) NOT NULL
- `content`: TEXT NOT NULL

### Table 6: `candidate_interview_practice_sessions`
Logs candidate mock sessions, system design sketches, and coding drills.
- `id`: BIGSERIAL PRIMARY KEY
- `candidate_user_id`: BIGINT NOT NULL (FK `users(id)` ON DELETE CASCADE)
- `plan_id`: BIGINT (FK `candidate_interview_prep_plans(id)` ON DELETE SET NULL)
- `interview_id`: BIGINT (FK `interviews(id)` ON DELETE SET NULL)
- `title`: VARCHAR(255) NOT NULL
- `practice_category`: VARCHAR(64) NOT NULL DEFAULT 'GENERAL_REVISION'
- `session_date`: TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
- `duration_minutes`: INT NOT NULL DEFAULT 30
- `topics_practiced`: TEXT
- `personal_reflection`: TEXT
- `self_reported_confidence`: VARCHAR(32) DEFAULT 'MEDIUM'

### Table 7: `candidate_interview_prep_templates`
System and candidate-owned preparation blueprints.
- `id`: BIGSERIAL PRIMARY KEY
- `title`: VARCHAR(255) NOT NULL
- `description`: TEXT
- `category`: VARCHAR(64) NOT NULL DEFAULT 'GENERAL'
- `is_system_template`: BOOLEAN NOT NULL DEFAULT TRUE
- `created_by_user_id`: BIGINT (FK `users(id)` ON DELETE CASCADE)
- `template_items_json`: TEXT NOT NULL

---

## 3. Seeded Data Evidence
The migration successfully seeded:
- 4 comprehensive system templates:
  - Technical Software Engineer Interview Prep
  - Behavioral & STAR Method Interview Prep
  - System Design & Distributed Systems Prep
  - Pre-Interview Logistics & Equipment Checklist
- 6 curated preparation guides covering behavioral, architecture, company research, and etiquette.

