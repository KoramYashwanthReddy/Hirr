# Database & Migration Report — V114_1

## 1. Schema Changes
To support Module 50's requirements without breaking existing candidate models or recruitment pipelines, non-destructive migration script `V114_1__candidate_career_passport_and_reusable_application_kit.sql` was implemented.

---

## 2. DDL Specification

```sql
-- 1. Candidate Saved Cover Letters Table
CREATE TABLE IF NOT EXISTS candidate_cover_letters (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(150) NOT NULL,
    content TEXT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cover_letters_user_id ON candidate_cover_letters(user_id);
CREATE INDEX IF NOT EXISTS idx_cover_letters_user_default ON candidate_cover_letters(user_id, is_default);

-- 2. Candidate Reusable Application Answers Table
CREATE TABLE IF NOT EXISTS candidate_reusable_answers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    question_key VARCHAR(100) NOT NULL,
    question_label VARCHAR(255),
    answer_text TEXT NOT NULL,
    category VARCHAR(50) DEFAULT 'GENERAL',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_question_key UNIQUE (user_id, question_key)
);

CREATE INDEX IF NOT EXISTS idx_reusable_answers_user ON candidate_reusable_answers(user_id);
CREATE INDEX IF NOT EXISTS idx_reusable_answers_user_category ON candidate_reusable_answers(user_id, category);

-- 3. Add Cover Letter Content Column to Historical Job Applications
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'cover_letter_content'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN cover_letter_content TEXT;
    END IF;
END $$;
```

---

## 3. Database Integrity & Safety Verification
- **Cascade Safety**: Foreign keys to `users(id)` specify `ON DELETE CASCADE` ensuring complete erasure if a user exercises their right to be forgotten.
- **Unique Constraint**: `uk_user_question_key` guarantees that each candidate has at most one saved answer per normalized question key, avoiding ambiguous prefill behavior.
- **Zero Loss / Non-Destructive**: No existing tables, views, or sequences were altered destructively.
- **PostgreSQL 5432 Invariant**: Migration conforms to standard PostgreSQL 15/16 DDL semantics.

