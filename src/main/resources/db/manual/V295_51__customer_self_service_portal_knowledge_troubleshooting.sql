-- ============================================================================
-- MODULE 137: Customer Self-Service Portal, Knowledge Base & Guided Troubleshooting
-- Migration: V295_51__customer_self_service_portal_knowledge_troubleshooting.sql
-- ============================================================================

-- 1. Self-Service Extended Article Governance & Audience Metadata
CREATE TABLE IF NOT EXISTS app_self_service_article_metadata (
    id                              BIGSERIAL PRIMARY KEY,
    article_id                      VARCHAR(64) NOT NULL UNIQUE,
    supported_feature               VARCHAR(128) NOT NULL DEFAULT 'GENERAL_SUPPORT',
    intended_audience               VARCHAR(64) NOT NULL DEFAULT 'ALL_USERS', -- ALL_USERS, CANDIDATE, RECRUITER, COMPANY_ADMIN, COMPANY_OWNER, HIRING_MANAGER, INTERVIEWER, SUPPORT_STAFF
    related_article_ids_csv         VARCHAR(512),
    applicable_product_version      VARCHAR(64) DEFAULT '2026.11',
    reviewer_id                     VARCHAR(128),
    reviewer_name                   VARCHAR(128),
    last_reviewed_at                TIMESTAMP WITH TIME ZONE,
    next_review_due_at              TIMESTAMP WITH TIME ZONE,
    review_outcome                  VARCHAR(64) DEFAULT 'APPROVED', -- APPROVED, NEEDS_REVISION, OVERDUE
    required_corrections            TEXT,
    related_incident_ref            VARCHAR(64),
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ssp_meta_article ON app_self_service_article_metadata(article_id);
CREATE INDEX IF NOT EXISTS idx_ssp_meta_feature ON app_self_service_article_metadata(supported_feature);
CREATE INDEX IF NOT EXISTS idx_ssp_meta_audience ON app_self_service_article_metadata(intended_audience);
CREATE INDEX IF NOT EXISTS idx_ssp_meta_review_due ON app_self_service_article_metadata(next_review_due_at);

-- 2. Version-Pinned Troubleshooting Session Snapshots (INV-SSP-03)
CREATE TABLE IF NOT EXISTS app_self_service_session_snapshots (
    id                              BIGSERIAL PRIMARY KEY,
    session_id                      VARCHAR(64) NOT NULL UNIQUE,
    flow_id                         VARCHAR(64) NOT NULL,
    flow_version                    INTEGER NOT NULL,
    nodes_snapshot_json             TEXT NOT NULL,
    preconditions_text              TEXT,
    completion_criteria_text        TEXT,
    linked_article_ids_csv          VARCHAR(512),
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ssp_snap_session ON app_self_service_session_snapshots(session_id);
CREATE INDEX IF NOT EXISTS idx_ssp_snap_flow ON app_self_service_session_snapshots(flow_id, flow_version);

-- 3. Idempotent Context-Preserving Self-Service Ticket Escalations (INV-SSP-05)
CREATE TABLE IF NOT EXISTS app_self_service_escalations (
    id                              BIGSERIAL PRIMARY KEY,
    escalation_id                   VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key                 VARCHAR(128) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    user_id                         BIGINT,
    user_email                      VARCHAR(256) NOT NULL,
    user_role                       VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128),
    source_type                     VARCHAR(64) NOT NULL, -- ARTICLE_DETAIL, KNOWLEDGE_SEARCH, TROUBLESHOOTING_SESSION, CONTEXTUAL_HELP
    selected_category               VARCHAR(128) NOT NULL,
    feature_context                 VARCHAR(128),
    viewed_article_ids_json         TEXT,
    troubleshooting_session_id      VARCHAR(64),
    flow_id                         VARCHAR(64),
    flow_version                    INTEGER,
    answers_snapshot_json           TEXT,
    confirmed_observations          TEXT,
    steps_attempted                 TEXT,
    user_confirmed_outcome          VARCHAR(64) NOT NULL DEFAULT 'UNRESOLVED',
    concise_problem_summary         TEXT NOT NULL,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ssp_esc_ticket ON app_self_service_escalations(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_ssp_esc_user ON app_self_service_escalations(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_ssp_esc_company ON app_self_service_escalations(company_id);

-- ============================================================================
-- Baseline Seed Data for Self-Service Metadata
-- ============================================================================

INSERT INTO app_self_service_article_metadata (
    article_id, supported_feature, intended_audience, related_article_ids_csv,
    applicable_product_version, reviewer_id, reviewer_name,
    last_reviewed_at, next_review_due_at, review_outcome
) VALUES
(
    'KB-ACCT-101', 'ACCOUNT_ACCESS', 'ALL_USERS', 'KB-PROF-102,KB-PRIV-105',
    '2026.11', 'mgr.elena@hirrapp.com', 'Elena Vance (Knowledge Lead)',
    CURRENT_TIMESTAMP - INTERVAL '5 days', CURRENT_TIMESTAMP + INTERVAL '85 days', 'APPROVED'
),
(
    'KB-RECR-201', 'RECRUITMENT_WORKFLOWS', 'RECRUITER', 'KB-INTV-202',
    '2026.11', 'mgr.elena@hirrapp.com', 'Elena Vance (Knowledge Lead)',
    CURRENT_TIMESTAMP - INTERVAL '10 days', CURRENT_TIMESTAMP + INTERVAL '80 days', 'APPROVED'
),
(
    'KB-BILL-301', 'SUBSCRIPTION_BILLING', 'COMPANY_ADMIN', 'KB-ACCT-101',
    '2026.11', 'mgr.elena@hirrapp.com', 'Elena Vance (Knowledge Lead)',
    CURRENT_TIMESTAMP - INTERVAL '120 days', CURRENT_TIMESTAMP - INTERVAL '5 days', 'OVERDUE'
)
ON CONFLICT (article_id) DO NOTHING;

