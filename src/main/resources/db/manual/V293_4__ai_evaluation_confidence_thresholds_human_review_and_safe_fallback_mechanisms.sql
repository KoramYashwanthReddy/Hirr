-- ============================================================================
-- V293_4__ai_evaluation_confidence_thresholds_human_review_and_safe_fallback_mechanisms.sql
-- HirrApp — Module 85: AI Evaluation, Confidence Thresholds, Human Review & Safe Fallback Mechanisms
-- Phase 17: AI-Assisted Support Services (Phase Final Module)
-- ============================================================================

-- 1. AI Evaluation Policies Table
CREATE TABLE IF NOT EXISTS support_ai_evaluation_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    policy_name VARCHAR(128) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    min_acceptance_score DOUBLE PRECISION NOT NULL DEFAULT 0.80,
    review_threshold_score DOUBLE PRECISION NOT NULL DEFAULT 0.60,
    require_evidence_check BOOLEAN NOT NULL DEFAULT TRUE,
    require_structural_check BOOLEAN NOT NULL DEFAULT TRUE,
    require_human_review BOOLEAN NOT NULL DEFAULT FALSE,
    fallback_strategy VARCHAR(32) NOT NULL DEFAULT 'MANUAL_WORKFLOW', -- MANUAL_WORKFLOW, DETERMINISTIC_PROCESSING, HUMAN_REVIEW, PARTIAL_RESULT, REJECT
    policy_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- DRAFT, PENDING_APPROVAL, APPROVED, ACTIVE, RETIRED
    created_by VARCHAR(64) NOT NULL,
    approved_by VARCHAR(64),
    activated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_saep_policy_id ON support_ai_evaluation_policies (policy_id);
CREATE INDEX IF NOT EXISTS idx_saep_op_status ON support_ai_evaluation_policies (operation_type, status);
CREATE INDEX IF NOT EXISTS idx_saep_company ON support_ai_evaluation_policies (company_id);
CREATE INDEX IF NOT EXISTS idx_saep_created_at ON support_ai_evaluation_policies (created_at DESC);

-- 2. AI Evaluations Table
CREATE TABLE IF NOT EXISTS support_ai_evaluations (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id VARCHAR(64) NOT NULL UNIQUE,
    request_id VARCHAR(64),
    ticket_reference VARCHAR(64) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    policy_id VARCHAR(64) NOT NULL,
    policy_version INTEGER NOT NULL DEFAULT 1,
    provider_confidence DOUBLE PRECISION,
    relevance_score DOUBLE PRECISION,
    evidence_coverage DOUBLE PRECISION,
    structural_validity VARCHAR(32) NOT NULL DEFAULT 'PASSED', -- PASSED, WARNING, FAILED
    evidence_validity VARCHAR(32) NOT NULL DEFAULT 'PASSED', -- PASSED, WARNING, FAILED, NOT_APPLICABLE
    operation_check_validity VARCHAR(32) NOT NULL DEFAULT 'PASSED', -- PASSED, WARNING, FAILED
    disposition VARCHAR(32) NOT NULL, -- ACCEPTED, ACCEPTED_WITH_WARNINGS, REQUIRES_REVIEW, REJECTED, FALLBACK_APPLIED, PROCESSING_FAILED
    requires_human_review BOOLEAN NOT NULL DEFAULT FALSE,
    fallback_applied BOOLEAN NOT NULL DEFAULT FALSE,
    fallback_strategy VARCHAR(32),
    fallback_reason TEXT,
    validation_warnings TEXT,
    evaluated_content TEXT,
    evaluated_by_user_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sae_eval_id ON support_ai_evaluations (evaluation_id);
CREATE INDEX IF NOT EXISTS idx_sae_ticket_ref ON support_ai_evaluations (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sae_op_type ON support_ai_evaluations (operation_type);
CREATE INDEX IF NOT EXISTS idx_sae_disposition ON support_ai_evaluations (disposition);
CREATE INDEX IF NOT EXISTS idx_sae_created_at ON support_ai_evaluations (created_at DESC);

-- 3. AI Human Review Requests Table
CREATE TABLE IF NOT EXISTS support_ai_review_requests (
    id BIGSERIAL PRIMARY KEY,
    review_id VARCHAR(64) NOT NULL UNIQUE,
    evaluation_id VARCHAR(64) NOT NULL,
    ticket_reference VARCHAR(64) NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    policy_id VARCHAR(64) NOT NULL,
    policy_version INTEGER NOT NULL DEFAULT 1,
    review_reason VARCHAR(256) NOT NULL,
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM', -- LOW, MEDIUM, HIGH, URGENT
    confidence_score DOUBLE PRECISION,
    proposed_output TEXT NOT NULL,
    validation_warnings TEXT,
    supporting_evidence TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, ASSIGNED, IN_REVIEW, APPROVED, REJECTED, CHANGES_REQUESTED, CANCELLED
    assigned_reviewer_id VARCHAR(64),
    assigned_reviewer_name VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sarr_review_id ON support_ai_review_requests (review_id);
CREATE INDEX IF NOT EXISTS idx_sarr_eval_id ON support_ai_review_requests (evaluation_id);
CREATE INDEX IF NOT EXISTS idx_sarr_status ON support_ai_review_requests (status);
CREATE INDEX IF NOT EXISTS idx_sarr_assigned_to ON support_ai_review_requests (assigned_reviewer_id);
CREATE INDEX IF NOT EXISTS idx_sarr_created_at ON support_ai_review_requests (created_at DESC);

-- 4. AI Human Review Decisions Table
CREATE TABLE IF NOT EXISTS support_ai_review_decisions (
    id BIGSERIAL PRIMARY KEY,
    decision_id VARCHAR(64) NOT NULL UNIQUE,
    review_id VARCHAR(64) NOT NULL,
    reviewer_id VARCHAR(64) NOT NULL,
    reviewer_name VARCHAR(128) NOT NULL,
    reviewer_role VARCHAR(64) NOT NULL,
    decision VARCHAR(32) NOT NULL, -- APPROVE, REJECT, REQUEST_CHANGES, EDIT_AND_APPROVE, CANCEL
    feedback_code VARCHAR(64) NOT NULL, -- UNSUPPORTED_CLAIM, INCORRECT_CLASSIFICATION, IRRELEVANT_RECOMMENDATION, MISSING_EVIDENCE, PRIVACY_CONCERN, INCOMPLETE_SUMMARY, UNSAFE_TROUBLESHOOTING_STEP, FORMATTING_PROBLEM, OTHER
    decision_reason TEXT NOT NULL,
    edited_content TEXT,
    policy_version_applied INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sardec_decision_id ON support_ai_review_decisions (decision_id);
CREATE INDEX IF NOT EXISTS idx_sardec_review_id ON support_ai_review_decisions (review_id);
CREATE INDEX IF NOT EXISTS idx_sardec_reviewer_id ON support_ai_review_decisions (reviewer_id);
CREATE INDEX IF NOT EXISTS idx_sardec_created_at ON support_ai_review_decisions (created_at DESC);

-- Baseline Seed Records
INSERT INTO support_ai_evaluation_policies (
    policy_id, policy_name, operation_type, company_id, min_acceptance_score,
    review_threshold_score, require_evidence_check, require_structural_check,
    require_human_review, fallback_strategy, policy_version, status,
    created_by, approved_by, activated_at, created_at, updated_at
) VALUES
(
    'POL-REPLY-01', 'Default Agent Reply Draft Governance Policy', 'REPLY_ASSISTANCE', NULL,
    0.80, 0.60, TRUE, TRUE, FALSE, 'MANUAL_WORKFLOW', 1, 'ACTIVE',
    'system_admin', 'sec_director', NOW(), NOW(), NOW()
),
(
    'POL-CLASSIFY-01', 'Default Ticket Triage Classification Policy', 'TICKET_CLASSIFICATION', NULL,
    0.85, 0.65, TRUE, TRUE, FALSE, 'DETERMINISTIC_PROCESSING', 1, 'ACTIVE',
    'system_admin', 'sec_director', NOW(), NOW(), NOW()
),
(
    'POL-SUMMARY-01', 'Default Conversation Summarization Governance Policy', 'CONVERSATION_SUMMARIZATION', NULL,
    0.75, 0.50, TRUE, TRUE, FALSE, 'PARTIAL_RESULT', 1, 'ACTIVE',
    'system_admin', 'sec_director', NOW(), NOW(), NOW()
),
(
    'POL-TROUBLE-01', 'Default Troubleshooting Diagnostic Policy', 'TROUBLESHOOTING_RECOMMENDATION', NULL,
    0.85, 0.70, TRUE, TRUE, TRUE, 'HUMAN_REVIEW', 1, 'ACTIVE',
    'system_admin', 'sec_director', NOW(), NOW(), NOW()
)
ON CONFLICT (policy_id) DO NOTHING;

INSERT INTO support_ai_evaluations (
    evaluation_id, request_id, ticket_reference, operation_type, company_id,
    policy_id, policy_version, provider_confidence, relevance_score, evidence_coverage,
    structural_validity, evidence_validity, operation_check_validity, disposition,
    requires_human_review, fallback_applied, fallback_strategy, fallback_reason,
    validation_warnings, evaluated_content, evaluated_by_user_id, created_at
) VALUES (
    'EVAL-1001', 'REQ-AI-1001', 'HIRR-TK-1001', 'REPLY_ASSISTANCE', 'COMP-ACME',
    'POL-REPLY-01', 1, 0.88, 0.92, 1.0,
    'PASSED', 'PASSED', 'PASSED', 'ACCEPTED',
    FALSE, FALSE, NULL, NULL,
    NULL, 'Hello, I reviewed your document upload failure and have refreshed your session.', '20', NOW()
)
ON CONFLICT (evaluation_id) DO NOTHING;

INSERT INTO support_ai_review_requests (
    review_id, evaluation_id, ticket_reference, operation_type, company_id,
    policy_id, policy_version, review_reason, priority, confidence_score,
    proposed_output, validation_warnings, supporting_evidence, status,
    assigned_reviewer_id, assigned_reviewer_name, created_at, updated_at
) VALUES (
    'REV-1001', 'EVAL-1001', 'HIRR-TK-1001', 'TROUBLESHOOTING_RECOMMENDATION', 'COMP-ACME',
    'POL-TROUBLE-01', 1, 'Diagnostic recommendation requires senior lead validation before customer execution',
    'HIGH', 0.72,
    'Run sandbox webhook replay for invoice id INV-9901', 'Potentially triggers state change in sandbox environment',
    'KB-DOCS-401 Stripe Webhook Troubleshooting', 'PENDING',
    '15', 'Senior Support Lead', NOW(), NOW()
)
ON CONFLICT (review_id) DO NOTHING;

