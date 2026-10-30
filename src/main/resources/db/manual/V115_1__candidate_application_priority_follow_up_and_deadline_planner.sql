-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V115.1
-- DOMAIN: CANDIDATE_APPLICATION_PLANNER
-- DESCRIPTION: Module 51 - Candidate Application Priority, Follow-Up & Deadline Planner
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

-- 1. Candidate Application Personal Priorities
CREATE TABLE IF NOT EXISTS candidate_application_priorities (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cand_app_priority_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cand_app_priority_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT uq_cand_app_priority_user_app UNIQUE (user_id, application_id)
);

CREATE INDEX IF NOT EXISTS idx_cand_app_priority_user_prio
    ON candidate_application_priorities(user_id, priority);

CREATE INDEX IF NOT EXISTS idx_cand_app_priority_app_id
    ON candidate_application_priorities(application_id);

-- 2. Candidate Personal Planner Tasks & Deadlines
CREATE TABLE IF NOT EXISTS candidate_planner_tasks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    application_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL DEFAULT 'FOLLOW_UP',
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    due_date TIMESTAMP WITH TIME ZONE,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cand_planner_task_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cand_planner_task_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_cand_planner_task_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cand_planner_task_user_status_due
    ON candidate_planner_tasks(user_id, is_completed, due_date);

CREATE INDEX IF NOT EXISTS idx_cand_planner_task_app_id
    ON candidate_planner_tasks(application_id);

CREATE INDEX IF NOT EXISTS idx_cand_planner_task_interview_id
    ON candidate_planner_tasks(interview_id);

-- 3. Candidate Planner Reminders
CREATE TABLE IF NOT EXISTS candidate_planner_reminders (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    remind_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reminder_type VARCHAR(30) NOT NULL DEFAULT 'AT_DUE_TIME',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    sent_at TIMESTAMP WITH TIME ZONE,
    idempotency_key VARCHAR(255) UNIQUE,
    error_message VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cand_planner_reminder_task FOREIGN KEY (task_id) REFERENCES candidate_planner_tasks(id) ON DELETE CASCADE,
    CONSTRAINT fk_cand_planner_reminder_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cand_planner_reminder_status_remind
    ON candidate_planner_reminders(status, remind_at);

CREATE INDEX IF NOT EXISTS idx_cand_planner_reminder_task_id
    ON candidate_planner_reminders(task_id);

CREATE INDEX IF NOT EXISTS idx_cand_planner_reminder_user_id
    ON candidate_planner_reminders(user_id);

COMMENT ON TABLE candidate_application_priorities IS 'Candidate-assigned personal priorities and private notes for job applications';
COMMENT ON TABLE candidate_planner_tasks IS 'Candidate-owned personal follow-up tasks, deadlines, and preparation activities';
COMMENT ON TABLE candidate_planner_reminders IS 'Scheduled reminder metadata for candidate personal planner tasks';

