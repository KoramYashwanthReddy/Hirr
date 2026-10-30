-- V119_1: Collaborative Hiring Calibration & Decision Consensus Workspace (Module 55)

-- 1. Hiring Calibration Workspaces
CREATE TABLE IF NOT EXISTS hiring_calibration_workspaces (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL,
    consensus_status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEWS',
    consensus_outcome VARCHAR(50),
    consensus_rationale TEXT,
    consensus_recorded_by_user_id BIGINT REFERENCES users(id),
    consensus_recorded_at TIMESTAMP WITH TIME ZONE,
    decision_readiness_status VARCHAR(50) NOT NULL DEFAULT 'NOT_READY',
    decision_blockers_json TEXT,
    hiring_decision_id BIGINT REFERENCES hiring_decisions(id) ON DELETE SET NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_calibration_workspace_app 
    ON hiring_calibration_workspaces (company_id, application_id);

CREATE INDEX IF NOT EXISTS idx_calibration_workspace_company_job 
    ON hiring_calibration_workspaces (company_id, job_id);

CREATE INDEX IF NOT EXISTS idx_calibration_workspace_status 
    ON hiring_calibration_workspaces (company_id, consensus_status);

-- 2. Calibration Discussion Topics
CREATE TABLE IF NOT EXISTS calibration_discussion_topics (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL REFERENCES hiring_calibration_workspaces(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    criterion_id BIGINT,
    criterion_name VARCHAR(200),
    topic_type VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    resolution_rationale TEXT,
    resolved_by_user_id BIGINT REFERENCES users(id),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_calibration_topics_workspace 
    ON calibration_discussion_topics (workspace_id, status);

CREATE INDEX IF NOT EXISTS idx_calibration_topics_company 
    ON calibration_discussion_topics (company_id);

-- 3. Calibration Discussion Comments
CREATE TABLE IF NOT EXISTS calibration_discussion_comments (
    id BIGSERIAL PRIMARY KEY,
    topic_id BIGINT NOT NULL REFERENCES calibration_discussion_topics(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    author_user_id BIGINT NOT NULL REFERENCES users(id),
    comment_text TEXT NOT NULL,
    agreement_flag VARCHAR(30) DEFAULT 'NONE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_calibration_comments_topic 
    ON calibration_discussion_comments (topic_id, created_at ASC);

-- 4. Calibration Action Items
CREATE TABLE IF NOT EXISTS calibration_action_items (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL REFERENCES hiring_calibration_workspaces(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    topic_id BIGINT REFERENCES calibration_discussion_topics(id) ON DELETE SET NULL,
    title VARCHAR(255) NOT NULL,
    assigned_to_user_id BIGINT NOT NULL REFERENCES users(id),
    due_date TIMESTAMP WITH TIME ZONE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    resolution_notes TEXT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_calibration_actions_workspace 
    ON calibration_action_items (workspace_id, status);

CREATE INDEX IF NOT EXISTS idx_calibration_actions_assignee 
    ON calibration_action_items (company_id, assigned_to_user_id, status);

-- 5. Calibration Consensus History (Immutable Audit Log)
CREATE TABLE IF NOT EXISTS calibration_consensus_history (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL REFERENCES hiring_calibration_workspaces(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id),
    previous_status VARCHAR(50),
    new_status VARCHAR(50) NOT NULL,
    consensus_outcome VARCHAR(50),
    rationale TEXT NOT NULL,
    participating_reviewers_json TEXT,
    outstanding_reviewers_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_calibration_history_workspace 
    ON calibration_consensus_history (workspace_id, created_at DESC);
