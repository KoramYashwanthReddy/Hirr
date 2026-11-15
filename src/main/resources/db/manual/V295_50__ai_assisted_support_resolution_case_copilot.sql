-- ============================================================================
-- MODULE 136: AI-Assisted Support Resolution & Intelligent Case Copilot
-- Migration: V295_50__ai_assisted_support_resolution_case_copilot.sql
-- ============================================================================

-- 1. Structured Ticket & Conversation Summaries
CREATE TABLE IF NOT EXISTS app_ai_copilot_summaries (
    id                              BIGSERIAL PRIMARY KEY,
    summary_id                      VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL,
    reported_problem                TEXT NOT NULL,
    affected_functionality          VARCHAR(256) NOT NULL,
    chronology_json                 TEXT NOT NULL,
    attempted_troubleshooting       TEXT NOT NULL,
    observed_errors                 TEXT,
    current_status                  VARCHAR(64) NOT NULL,
    confirmed_findings              TEXT NOT NULL,
    unresolved_questions            TEXT,
    authorized_internal_notes_summary TEXT,
    suggested_next_steps            TEXT NOT NULL,
    source_message_count            INTEGER NOT NULL DEFAULT 0,
    latest_source_message_id        VARCHAR(128),
    source_references_json          TEXT,
    is_stale                        BOOLEAN NOT NULL DEFAULT FALSE,
    provider_id                     VARCHAR(64) NOT NULL,
    model_id                        VARCHAR(64) NOT NULL,
    generation_mode                 VARCHAR(64) NOT NULL DEFAULT 'HYBRID_GROUNDED',
    redaction_applied               BOOLEAN NOT NULL DEFAULT TRUE,
    generated_by                    VARCHAR(128) NOT NULL,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_sum_ticket ON app_ai_copilot_summaries(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cop_sum_company ON app_ai_copilot_summaries(company_id);

-- 2. Knowledge-Grounded Troubleshooting Recommendations
CREATE TABLE IF NOT EXISTS app_ai_copilot_recommendations (
    id                              BIGSERIAL PRIMARY KEY,
    recommendation_id               VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL,
    suggested_action                TEXT NOT NULL,
    relevance_explanation           TEXT NOT NULL,
    evidence_type                   VARCHAR(64) NOT NULL, -- DOCUMENTED_PROCEDURE, SIMILAR_HISTORICAL_CASE, VERIFIED_FINDING, MODEL_HYPOTHESIS
    evidence_strength               VARCHAR(32) NOT NULL, -- HIGH, MEDIUM, LOW, INSUFFICIENT_EVIDENCE
    source_references_json          TEXT NOT NULL,
    source_version                  VARCHAR(64),
    applicable_conditions           TEXT,
    expected_result                 TEXT,
    verification_steps              TEXT,
    known_limitations               TEXT,
    is_destructive                  BOOLEAN NOT NULL DEFAULT FALSE,
    agent_decision                  VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, ACCEPTED, REJECTED
    reviewed_by                     VARCHAR(128),
    reviewed_at                     TIMESTAMP WITH TIME ZONE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_rec_ticket ON app_ai_copilot_recommendations(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cop_rec_company ON app_ai_copilot_recommendations(company_id);
CREATE INDEX IF NOT EXISTS idx_cop_rec_evidence ON app_ai_copilot_recommendations(evidence_type);

-- 3. AI-Generated Customer Response Drafts (Human-in-the-Loop)
CREATE TABLE IF NOT EXISTS app_ai_copilot_drafts (
    id                              BIGSERIAL PRIMARY KEY,
    draft_id                        VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL,
    draft_content                   TEXT NOT NULL,
    edited_content                  TEXT,
    agent_instructions              TEXT,
    source_references_json          TEXT,
    provider_id                     VARCHAR(64) NOT NULL,
    model_id                        VARCHAR(64) NOT NULL,
    prompt_template_version         VARCHAR(32) NOT NULL DEFAULT 'v1.0-module136',
    validation_status               VARCHAR(32) NOT NULL DEFAULT 'PASSED', -- PASSED, SCRUBBED_INTERNAL_NOTE, BLOCKED_PROHIBITED_PROMISE
    internal_notes_scrubbed         BOOLEAN NOT NULL DEFAULT TRUE,
    policy_warnings_json            TEXT,
    draft_status                    VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW', -- PENDING_REVIEW, EDITED, APPROVED_AND_INSERTED, SENT_VIA_WORKFLOW, DISCARDED
    requires_human_approval         BOOLEAN NOT NULL DEFAULT TRUE,
    dispatched_message_id           VARCHAR(128),
    created_by                      VARCHAR(128) NOT NULL,
    reviewed_by                     VARCHAR(128),
    approved_at                     TIMESTAMP WITH TIME ZONE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_drf_ticket ON app_ai_copilot_drafts(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cop_drf_company ON app_ai_copilot_drafts(company_id);
CREATE INDEX IF NOT EXISTS idx_cop_drf_status ON app_ai_copilot_drafts(draft_status);

-- 4. Missing-Information Detection Findings
CREATE TABLE IF NOT EXISTS app_ai_copilot_missing_info (
    id                              BIGSERIAL PRIMARY KEY,
    finding_id                      VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL,
    missing_category                VARCHAR(64) NOT NULL, -- REPRODUCTION_STEPS, ERROR_DETAILS, TIMESTAMPS, EXPECTED_BEHAVIOR, BUSINESS_IMPACT, ENVIRONMENT_DETAILS, CONFLICTING_STATEMENTS
    description                     TEXT NOT NULL,
    why_it_matters                  TEXT NOT NULL,
    suggested_question              TEXT NOT NULL,
    necessity                       VARCHAR(32) NOT NULL DEFAULT 'REQUIRED', -- REQUIRED, OPTIONAL
    supporting_context              TEXT,
    status                          VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, INCLUDED_IN_DRAFT, DISMISSED
    dismissed_by                    VARCHAR(128),
    dismissal_reason                TEXT,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_mis_ticket ON app_ai_copilot_missing_info(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cop_mis_company ON app_ai_copilot_missing_info(company_id);

-- 5. Ticket Classification & Priority Recommendations
CREATE TABLE IF NOT EXISTS app_ai_copilot_classifications (
    id                              BIGSERIAL PRIMARY KEY,
    classification_id               VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL,
    recommended_category            VARCHAR(128) NOT NULL,
    recommended_product_area        VARCHAR(128) NOT NULL,
    recommended_issue_type          VARCHAR(128) NOT NULL,
    potential_duplicate_ticket_ref  VARCHAR(64),
    recommended_queue               VARCHAR(128) NOT NULL,
    recommended_severity            VARCHAR(32) NOT NULL,
    recommended_priority            VARCHAR(32) NOT NULL,
    current_ticket_priority         VARCHAR(32) NOT NULL,
    priority_downgrade_blocked      BOOLEAN NOT NULL DEFAULT FALSE,
    escalation_recommendation       VARCHAR(128),
    rationale                       TEXT NOT NULL,
    decision_status                 VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, ACCEPTED, EDITED, REJECTED
    decided_by                      VARCHAR(128),
    decided_at                      TIMESTAMP WITH TIME ZONE,
    decision_notes                  TEXT,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_cls_ticket ON app_ai_copilot_classifications(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cop_cls_company ON app_ai_copilot_classifications(company_id);

-- 6. Agent Feedback & Quality Evaluation Records
CREATE TABLE IF NOT EXISTS app_ai_copilot_feedback (
    id                              BIGSERIAL PRIMARY KEY,
    feedback_id                     VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference                VARCHAR(64) NOT NULL,
    company_id                      VARCHAR(128) NOT NULL,
    target_type                     VARCHAR(64) NOT NULL, -- SUMMARY, RECOMMENDATION, DRAFT, MISSING_INFO, CLASSIFICATION
    target_id                       VARCHAR(64) NOT NULL,
    usefulness                      VARCHAR(32) NOT NULL, -- USEFUL, NOT_USEFUL
    relevance                       VARCHAR(32) NOT NULL, -- RELEVANT, IRRELEVANT
    support_quality                 VARCHAR(32) NOT NULL, -- SUPPORTED, INSUFFICIENTLY_SUPPORTED
    correctness                     VARCHAR(32) NOT NULL, -- CORRECT, INCORRECT
    decision                        VARCHAR(32) NOT NULL, -- ACCEPTED, REJECTED
    edited_before_use               BOOLEAN NOT NULL DEFAULT FALSE,
    rejection_reason                TEXT,
    linked_source_refs_json         TEXT,
    agent_id                        VARCHAR(128) NOT NULL,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_fbk_ticket ON app_ai_copilot_feedback(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cop_fbk_company ON app_ai_copilot_feedback(company_id);
CREATE INDEX IF NOT EXISTS idx_cop_fbk_target ON app_ai_copilot_feedback(target_type, target_id);

-- 7. AI Copilot Usage, Cost, Quota & Abuse Tracking
CREATE TABLE IF NOT EXISTS app_ai_copilot_usage_quotas (
    id                              BIGSERIAL PRIMARY KEY,
    usage_id                        VARCHAR(64) NOT NULL UNIQUE,
    company_id                      VARCHAR(128) NOT NULL,
    user_id                         VARCHAR(128) NOT NULL,
    ticket_reference                VARCHAR(64),
    operation_type                  VARCHAR(64) NOT NULL,
    provider_id                     VARCHAR(64) NOT NULL,
    model_id                        VARCHAR(64) NOT NULL,
    input_char_count                INTEGER NOT NULL DEFAULT 0,
    output_char_count               INTEGER NOT NULL DEFAULT 0,
    prompt_tokens                   INTEGER NOT NULL DEFAULT 0,
    completion_tokens               INTEGER NOT NULL DEFAULT 0,
    estimated_cost_usd              NUMERIC(12, 6) NOT NULL DEFAULT 0.000000,
    latency_ms                      BIGINT NOT NULL DEFAULT 0,
    outcome                         VARCHAR(32) NOT NULL, -- SUCCESS, FALLBACK, REJECTED, FAILED
    failure_category                VARCHAR(64) NOT NULL DEFAULT 'NONE',
    redaction_applied               BOOLEAN NOT NULL DEFAULT TRUE,
    prompt_injection_detected       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cop_usg_company ON app_ai_copilot_usage_quotas(company_id, created_at);
CREATE INDEX IF NOT EXISTS idx_cop_usg_user ON app_ai_copilot_usage_quotas(user_id, created_at);
CREATE INDEX IF NOT EXISTS idx_cop_usg_outcome ON app_ai_copilot_usage_quotas(outcome);

-- ============================================================================
-- Baseline Seed Data for Verification & Demonstration
-- ============================================================================

INSERT INTO app_ai_copilot_summaries (
    summary_id, ticket_reference, company_id, reported_problem, affected_functionality,
    chronology_json, attempted_troubleshooting, observed_errors, current_status,
    confirmed_findings, unresolved_questions, authorized_internal_notes_summary,
    suggested_next_steps, source_message_count, latest_source_message_id,
    source_references_json, is_stale, provider_id, model_id, generation_mode,
    redaction_applied, generated_by
) VALUES (
    'COP-SUM-1001', 'TKT-2026-0101', 'COMP-ACME-01',
    'Enterprise SAML SSO login fails with HTTP 500 signature validation error after IdP certificate rotation.',
    'Enterprise Single Sign-On (Module 133) — SAML 2.0 Assertion Consumer Service',
    '[{"timestamp":"2026-11-15T09:00:00Z","actor":"CUSTOMER","event":"Reported SAML login failure following Okta signing certificate update."},{"timestamp":"2026-11-15T09:12:00Z","actor":"AGENT","event":"Requested IdP metadata fingerprint and assertion trace ID."}]',
    'Customer re-uploaded SAML metadata XML once, but active secondary verification certificate slot was not toggled.',
    'SAML_SIGNATURE_VALIDATION_FAILED (traceId: tr-88412a)',
    'IN_PROGRESS',
    'Confirmed findings: Ticket metadata and audit logs confirm IdP rotated X.509 signing certificate at 08:45 UTC while tenant IdP configuration still pins legacy fingerprint. Reported symptoms: Users receive SSO error banner.',
    'Has the customer confirmed whether Okta is signing both the SAML Response and the Assertion?',
    'Internal SRE note: Tenant COMP-ACME-01 has dual-certificate rollover available in SSO settings; do not reset their SCIM token.',
    '1. Guide customer to upload the new X.509 certificate into the secondary verification slot. 2. Verify SAML test login before removing legacy certificate.',
    2, 'MSG-2026-0101-02',
    '["TKT-2026-0101","MSG-2026-0101-01","MSG-2026-0101-02","KB-SSO-204"]',
    FALSE, 'MOCK_INTERNAL', 'hirr-mock-v1', 'HYBRID_GROUNDED', TRUE, 'agent.sarah@hirrapp.com'
) ON CONFLICT (summary_id) DO NOTHING;

INSERT INTO app_ai_copilot_recommendations (
    recommendation_id, ticket_reference, company_id, suggested_action, relevance_explanation,
    evidence_type, evidence_strength, source_references_json, source_version,
    applicable_conditions, expected_result, verification_steps, known_limitations,
    is_destructive, agent_decision
) VALUES (
    'COP-REC-1001', 'TKT-2026-0101', 'COMP-ACME-01',
    'Configure Dual-Certificate Rollover in Enterprise SSO Provider Settings and promote the new X.509 signing certificate.',
    'Matches error code SAML_SIGNATURE_VALIDATION_FAILED after IdP certificate rotation for tenant COMP-ACME-01.',
    'DOCUMENTED_PROCEDURE', 'HIGH',
    '[{"type":"KNOWLEDGE_ARTICLE","id":"KB-SSO-204","title":"Zero-Downtime SAML IdP Certificate Rotation"}]',
    'v3.2',
    'Applicable when tenant uses SAML 2.0 SSO and IdP rotates signing key without updating SP metadata.',
    'SAML assertion signatures validate against the newly uploaded X.509 certificate without user lockouts.',
    'Run the built-in SSO Test Connection probe and confirm audit event SSO_ASSERTION_VERIFIED.',
    'Requires tenant COMPANY_ADMIN or SUPPORT_SPECIALIST role to save IdP certificate changes.',
    FALSE, 'PENDING'
) ON CONFLICT (recommendation_id) DO NOTHING;

INSERT INTO app_ai_copilot_drafts (
    draft_id, ticket_reference, company_id, draft_content, agent_instructions,
    source_references_json, provider_id, model_id, prompt_template_version,
    validation_status, internal_notes_scrubbed, policy_warnings_json,
    draft_status, requires_human_approval, created_by
) VALUES (
    'COP-DRF-1001', 'TKT-2026-0101', 'COMP-ACME-01',
    'Hello,\n\nThank you for contacting HirrApp Enterprise Support regarding the SAML SSO login error (traceId: tr-88412a).\n\nBased on our approved procedure (KB-SSO-204: Zero-Downtime SAML IdP Certificate Rotation), this error occurs when the Identity Provider rotates its X.509 signing certificate while the previous certificate fingerprint is still pinned in your workspace SSO configuration.\n\nTo resolve this safely:\n1. Navigate to Organization Settings > Single Sign-On > Certificate Management.\n2. Upload your new Okta X.509 signing certificate into the Secondary Verification Certificate slot and save.\n3. Test a single user login, and once confirmed, promote the secondary certificate to Primary.\n\nCould you also confirm the exact UTC timestamp of your most recent failed login attempt and whether your IdP signs both the SAML Response and Assertion?\n\nBest regards,\nHirrApp Support Team',
    'Provide step-by-step SAML certificate rotation instructions grounded in KB-SSO-204 and ask for login timestamp confirmation.',
    '["TKT-2026-0101","KB-SSO-204"]',
    'MOCK_INTERNAL', 'hirr-mock-v1', 'v1.0-module136',
    'PASSED', TRUE, '[]',
    'PENDING_REVIEW', TRUE, 'agent.sarah@hirrapp.com'
) ON CONFLICT (draft_id) DO NOTHING;

INSERT INTO app_ai_copilot_missing_info (
    finding_id, ticket_reference, company_id, missing_category, description,
    why_it_matters, suggested_question, necessity, supporting_context, status
) VALUES (
    'COP-MIS-1001', 'TKT-2026-0101', 'COMP-ACME-01',
    'ENVIRONMENT_DETAILS',
    'SAML signing scope (Response-level vs. Assertion-level signature) is not specified in the ticket.',
    'Determining whether the IdP signs the outer Response, inner Assertion, or both is required to validate strict signature enforcement.',
    'Could you confirm in your Identity Provider SAML settings whether signature signing is set to "Assertion", "Response", or "Both"?',
    'REQUIRED',
    'Ticket TKT-2026-0101 mentions SAML_SIGNATURE_VALIDATION_FAILED but omits IdP signature scope configuration.',
    'OPEN'
) ON CONFLICT (finding_id) DO NOTHING;

INSERT INTO app_ai_copilot_classifications (
    classification_id, ticket_reference, company_id, recommended_category,
    recommended_product_area, recommended_issue_type, potential_duplicate_ticket_ref,
    recommended_queue, recommended_severity, recommended_priority,
    current_ticket_priority, priority_downgrade_blocked, escalation_recommendation,
    rationale, decision_status
) VALUES (
    'COP-CLS-1001', 'TKT-2026-0101', 'COMP-ACME-01',
    'IDENTITY_AND_ACCESS', 'ENTERPRISE_SSO', 'AUTHENTICATION_OUTAGE', NULL,
    'QUEUE-IAM-SPECIALISTS', 'SEV-2', 'HIGH',
    'HIGH', FALSE, 'ESCALATE_TO_IAM_SPECIALIST_IF_UNRESOLVED_IN_30M',
    'SAML signature validation failure affects enterprise login for tenant COMP-ACME-01; matches Identity & Access specialist queue.',
    'PENDING'
) ON CONFLICT (classification_id) DO NOTHING;

