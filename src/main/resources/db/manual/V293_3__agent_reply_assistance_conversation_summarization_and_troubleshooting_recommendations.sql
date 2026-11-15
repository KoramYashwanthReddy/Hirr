-- ============================================================================
-- V293_3__agent_reply_assistance_conversation_summarization_and_troubleshooting_recommendations.sql
-- HirrApp — Module 84: Agent Reply Assistance, Conversation Summarization & Troubleshooting Recommendations
-- Phase 17: AI-Assisted Support Services
-- ============================================================================

-- 1. AI Reply Drafts Table
CREATE TABLE IF NOT EXISTS support_ai_reply_drafts (
    id BIGSERIAL PRIMARY KEY,
    draft_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    creator_user_id VARCHAR(64) NOT NULL,
    creator_role VARCHAR(64) NOT NULL,
    draft_content TEXT NOT NULL,
    refinement_type VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'READY', -- GENERATING, READY, FAILED, INSERTED, DISCARDED
    referenced_article_ids VARCHAR(256),
    ai_assisted BOOLEAN NOT NULL DEFAULT TRUE,
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sard_draft_id ON support_ai_reply_drafts (draft_id);
CREATE INDEX IF NOT EXISTS idx_sard_ticket_ref ON support_ai_reply_drafts (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sard_status ON support_ai_reply_drafts (status);
CREATE INDEX IF NOT EXISTS idx_sard_created_at ON support_ai_reply_drafts (created_at DESC);

-- 2. AI Conversation Summaries Table
CREATE TABLE IF NOT EXISTS support_ai_conversation_summaries (
    id BIGSERIAL PRIMARY KEY,
    summary_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    issue_overview TEXT NOT NULL,
    customer_objective TEXT NOT NULL,
    important_facts TEXT,
    attempted_actions TEXT,
    current_status TEXT NOT NULL,
    outstanding_questions TEXT,
    unresolved_issues TEXT,
    suggested_next_steps TEXT,
    source_message_count INTEGER NOT NULL DEFAULT 0,
    latest_source_message_id VARCHAR(64),
    is_stale BOOLEAN NOT NULL DEFAULT FALSE,
    created_by_user_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sacs_summary_id ON support_ai_conversation_summaries (summary_id);
CREATE INDEX IF NOT EXISTS idx_sacs_ticket_ref ON support_ai_conversation_summaries (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sacs_created_at ON support_ai_conversation_summaries (created_at DESC);

-- 3. AI Troubleshooting Recommendations Table
CREATE TABLE IF NOT EXISTS support_ai_troubleshooting_recommendations (
    id BIGSERIAL PRIMARY KEY,
    recommendation_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    title VARCHAR(256) NOT NULL,
    description TEXT NOT NULL,
    rationale TEXT NOT NULL,
    steps_to_perform TEXT,
    expected_observation TEXT,
    evidence_to_collect TEXT,
    referenced_article_id VARCHAR(64),
    is_previously_attempted BOOLEAN NOT NULL DEFAULT FALSE,
    is_destructive BOOLEAN NOT NULL DEFAULT FALSE,
    decision_status VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, ACCEPTED, REJECTED, EXECUTED
    reviewed_by_user_id VARCHAR(64),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_satr_recommendation_id ON support_ai_troubleshooting_recommendations (recommendation_id);
CREATE INDEX IF NOT EXISTS idx_satr_ticket_ref ON support_ai_troubleshooting_recommendations (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_satr_decision_status ON support_ai_troubleshooting_recommendations (decision_status);

-- Baseline Seed Record for Reply Draft, Summary, and Recommendation
INSERT INTO support_ai_reply_drafts (
    draft_id, ticket_reference, company_id, creator_user_id, creator_role,
    draft_content, status, referenced_article_ids, ai_assisted, execution_time_ms, created_at, updated_at
) VALUES (
    'DFT-INIT-84001', 'HIRR-TK-1001', 'GLOBAL', 'SYSTEM', 'ROLE_SUPPORT_AGENT',
    'Thank you for reaching out regarding your pending company account verification. We have reviewed your business documentation and request that you upload a current tax certificate with matching legal entity names.',
    'READY', 'ART-VERIF-101', TRUE, 48, NOW(), NOW()
) ON CONFLICT (draft_id) DO NOTHING;

INSERT INTO support_ai_conversation_summaries (
    summary_id, ticket_reference, company_id, issue_overview, customer_objective,
    important_facts, attempted_actions, current_status, outstanding_questions,
    unresolved_issues, suggested_next_steps, source_message_count, latest_source_message_id,
    is_stale, created_by_user_id, created_at, updated_at
) VALUES (
    'SUM-INIT-84001', 'HIRR-TK-1001', 'GLOBAL',
    'Customer cannot complete company account verification due to document timeout.',
    'Complete tax credential upload and unlock company portal access.',
    'Certificate upload failed with error code 504 during verification API handoff.',
    'Customer re-attempted document upload twice without clearing browser cache.',
    'PENDING_VERIFICATION',
    'Is the employer identification number formatted with valid state tax syntax?',
    'API handoff timeout remains unconfirmed on backend payment gateway.',
    'Request customer upload clear PDF under 5MB and check certificate validity.',
    4, 'MSG-INIT-04', FALSE, 'SYSTEM', NOW(), NOW()
) ON CONFLICT (summary_id) DO NOTHING;

INSERT INTO support_ai_troubleshooting_recommendations (
    recommendation_id, ticket_reference, company_id, title, description,
    rationale, steps_to_perform, expected_observation, evidence_to_collect,
    referenced_article_id, is_previously_attempted, is_destructive, decision_status, created_at
) VALUES (
    'REC-INIT-84001', 'HIRR-TK-1001', 'GLOBAL',
    'Verify Tax Certificate Format & Size',
    'Inspect uploaded employer tax credentials to ensure PDF conformance and valid signature.',
    'Document upload gateway rejects files exceeding 5MB or non-standard PDF formats with generic timeout.',
    '1. Inspect customer upload size.\n2. Validate employer tax ID matches registered entity.\n3. Re-run document validation.',
    'Document parses without 504 gateway timeout.',
    'Upload transaction logs and MIME type verification.',
    'ART-VERIF-101', FALSE, FALSE, 'PENDING', NOW()
) ON CONFLICT (recommendation_id) DO NOTHING;

