-- =========================================================================
-- HIRRAPP MODULE 89 — Customer Satisfaction, Customer Effort & Repeat-Contact Analytics
-- Migration: V295_3
-- Tables: cx_surveys, cx_survey_versions, cx_survey_questions, cx_survey_options,
--         cx_feedback_invitations, cx_feedback_responses, cx_question_responses,
--         cx_repeat_contacts, cx_repeat_contact_corrections, cx_audit_events
-- =========================================================================

-- 1. Surveys Catalog
CREATE TABLE IF NOT EXISTS cx_surveys (
    id BIGSERIAL PRIMARY KEY,
    survey_id VARCHAR(64) NOT NULL UNIQUE,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    purpose VARCHAR(64) NOT NULL DEFAULT 'POST_RESOLUTION',
    category_scope VARCHAR(64) NOT NULL DEFAULT 'ALL',
    triggering_event VARCHAR(64) NOT NULL DEFAULT 'TICKET_RESOLVED',
    channel VARCHAR(32) NOT NULL DEFAULT 'PORTAL',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    current_version INT NOT NULL DEFAULT 1,
    default_csat_scale VARCHAR(32) NOT NULL DEFAULT 'FIVE_POINT',
    default_ces_scale VARCHAR(32) NOT NULL DEFAULT 'SEVEN_POINT',
    ces_direction VARCHAR(32) NOT NULL DEFAULT 'HIGHER_IS_EASIER',
    created_by_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxs_code ON cx_surveys (code);
CREATE INDEX IF NOT EXISTS idx_cxs_status ON cx_surveys (status);
CREATE INDEX IF NOT EXISTS idx_cxs_category ON cx_surveys (category_scope);

-- 2. Survey Versions (Immutable Published Snapshots)
CREATE TABLE IF NOT EXISTS cx_survey_versions (
    id BIGSERIAL PRIMARY KEY,
    version_id VARCHAR(64) NOT NULL UNIQUE,
    survey_id VARCHAR(64) NOT NULL REFERENCES cx_surveys(survey_id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
    survey_snapshot_json TEXT NOT NULL,
    published_by_id BIGINT,
    published_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cxs_survey_version UNIQUE (survey_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_cxsv_survey_id ON cx_survey_versions (survey_id);

-- 3. Survey Questions
CREATE TABLE IF NOT EXISTS cx_survey_questions (
    id BIGSERIAL PRIMARY KEY,
    question_id VARCHAR(64) NOT NULL UNIQUE,
    survey_id VARCHAR(64) NOT NULL REFERENCES cx_surveys(survey_id) ON DELETE CASCADE,
    question_text TEXT NOT NULL,
    question_type VARCHAR(32) NOT NULL,
    dimension VARCHAR(64) NOT NULL DEFAULT 'OVERALL_SATISFACTION',
    response_scale VARCHAR(32) NOT NULL DEFAULT 'FIVE_POINT',
    scale_min INT NOT NULL DEFAULT 1,
    scale_max INT NOT NULL DEFAULT 5,
    scale_low_label VARCHAR(64) DEFAULT 'Very Dissatisfied',
    scale_high_label VARCHAR(64) DEFAULT 'Very Satisfied',
    scale_direction VARCHAR(32) NOT NULL DEFAULT 'HIGHER_IS_EASIER',
    required_flag BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 1,
    options_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxsq_survey_id ON cx_survey_questions (survey_id);
CREATE INDEX IF NOT EXISTS idx_cxsq_dimension ON cx_survey_questions (dimension);

-- 4. Survey Options
CREATE TABLE IF NOT EXISTS cx_survey_options (
    id BIGSERIAL PRIMARY KEY,
    option_id VARCHAR(64) NOT NULL UNIQUE,
    question_id VARCHAR(64) NOT NULL REFERENCES cx_survey_questions(question_id) ON DELETE CASCADE,
    option_code VARCHAR(64) NOT NULL,
    option_label VARCHAR(255) NOT NULL,
    score_value DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    display_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxso_question_id ON cx_survey_options (question_id);

-- 5. Feedback Invitations
CREATE TABLE IF NOT EXISTS cx_feedback_invitations (
    id BIGSERIAL PRIMARY KEY,
    invitation_id VARCHAR(64) NOT NULL UNIQUE,
    invitation_reference VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL REFERENCES support_tickets(public_reference) ON DELETE CASCADE,
    ticket_id BIGINT,
    customer_id BIGINT NOT NULL,
    customer_email VARCHAR(128) NOT NULL,
    customer_name VARCHAR(128),
    company_id VARCHAR(64),
    company_name VARCHAR(255),
    survey_id VARCHAR(64) NOT NULL REFERENCES cx_surveys(survey_id),
    survey_version INT NOT NULL DEFAULT 1,
    invitation_token_hash VARCHAR(128),
    channel VARCHAR(32) NOT NULL DEFAULT 'PORTAL',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    failure_reason TEXT,
    sent_at TIMESTAMP WITHOUT TIME ZONE,
    opened_at TIMESTAMP WITHOUT TIME ZONE,
    responded_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cxfi_ticket_survey_ver UNIQUE (ticket_reference, survey_id, survey_version)
);

CREATE INDEX IF NOT EXISTS idx_cxfi_ticket_ref ON cx_feedback_invitations (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cxfi_customer_id ON cx_feedback_invitations (customer_id);
CREATE INDEX IF NOT EXISTS idx_cxfi_company_id ON cx_feedback_invitations (company_id);
CREATE INDEX IF NOT EXISTS idx_cxfi_status ON cx_feedback_invitations (status);
CREATE INDEX IF NOT EXISTS idx_cxfi_token_hash ON cx_feedback_invitations (invitation_token_hash);
CREATE INDEX IF NOT EXISTS idx_cxfi_created_at ON cx_feedback_invitations (created_at);

-- 6. Feedback Responses
CREATE TABLE IF NOT EXISTS cx_feedback_responses (
    id BIGSERIAL PRIMARY KEY,
    response_id VARCHAR(64) NOT NULL UNIQUE,
    invitation_id VARCHAR(64) REFERENCES cx_feedback_invitations(invitation_id) ON DELETE SET NULL,
    ticket_reference VARCHAR(32) NOT NULL REFERENCES support_tickets(public_reference) ON DELETE CASCADE,
    ticket_id BIGINT,
    customer_id BIGINT NOT NULL,
    customer_email VARCHAR(128) NOT NULL,
    customer_name VARCHAR(128),
    company_id VARCHAR(64),
    company_name VARCHAR(255),
    survey_id VARCHAR(64) NOT NULL REFERENCES cx_surveys(survey_id),
    survey_version INT NOT NULL DEFAULT 1,
    raw_csat_score DOUBLE PRECISION,
    normalized_csat_score DOUBLE PRECISION,
    raw_ces_score DOUBLE PRECISION,
    normalized_ces_score DOUBLE PRECISION,
    ces_direction VARCHAR(32) NOT NULL DEFAULT 'HIGHER_IS_EASIER',
    general_comment TEXT,
    sentiment VARCHAR(32) DEFAULT 'NEUTRAL',
    channel VARCHAR(32) NOT NULL DEFAULT 'PORTAL',
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxfr_ticket_ref ON cx_feedback_responses (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cxfr_customer_id ON cx_feedback_responses (customer_id);
CREATE INDEX IF NOT EXISTS idx_cxfr_company_id ON cx_feedback_responses (company_id);
CREATE INDEX IF NOT EXISTS idx_cxfr_survey_id ON cx_feedback_responses (survey_id);
CREATE INDEX IF NOT EXISTS idx_cxfr_submitted_at ON cx_feedback_responses (submitted_at);
CREATE INDEX IF NOT EXISTS idx_cxfr_sentiment ON cx_feedback_responses (sentiment);

-- 7. Question Responses
CREATE TABLE IF NOT EXISTS cx_question_responses (
    id BIGSERIAL PRIMARY KEY,
    response_id VARCHAR(64) NOT NULL REFERENCES cx_feedback_responses(response_id) ON DELETE CASCADE,
    question_id VARCHAR(64) NOT NULL,
    question_text TEXT NOT NULL,
    question_type VARCHAR(32) NOT NULL,
    dimension VARCHAR(64) NOT NULL,
    answer_value VARCHAR(255),
    numeric_score DOUBLE PRECISION,
    normalized_score DOUBLE PRECISION,
    text_comment TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxqr_response_id ON cx_question_responses (response_id);
CREATE INDEX IF NOT EXISTS idx_cxqr_dimension ON cx_question_responses (dimension);

-- 8. Repeat Contacts
CREATE TABLE IF NOT EXISTS cx_repeat_contacts (
    id BIGSERIAL PRIMARY KEY,
    repeat_id VARCHAR(64) NOT NULL UNIQUE,
    original_ticket_reference VARCHAR(32) NOT NULL REFERENCES support_tickets(public_reference) ON DELETE CASCADE,
    original_ticket_id BIGINT,
    subsequent_ticket_reference VARCHAR(32) NOT NULL REFERENCES support_tickets(public_reference) ON DELETE CASCADE,
    subsequent_ticket_id BIGINT,
    customer_id BIGINT NOT NULL,
    customer_email VARCHAR(128) NOT NULL,
    company_id VARCHAR(64),
    company_name VARCHAR(255),
    matching_method VARCHAR(64) NOT NULL,
    matching_confidence VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    matching_reason TEXT NOT NULL,
    elapsed_hours DOUBLE PRECISION NOT NULL,
    policy_version VARCHAR(32) NOT NULL DEFAULT 'v1.0',
    is_resolution_failure BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    detection_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_cxrc_subsequent_ticket UNIQUE (subsequent_ticket_reference)
);

CREATE INDEX IF NOT EXISTS idx_cxrc_orig_ticket ON cx_repeat_contacts (original_ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cxrc_subs_ticket ON cx_repeat_contacts (subsequent_ticket_reference);
CREATE INDEX IF NOT EXISTS idx_cxrc_customer_id ON cx_repeat_contacts (customer_id);
CREATE INDEX IF NOT EXISTS idx_cxrc_company_id ON cx_repeat_contacts (company_id);
CREATE INDEX IF NOT EXISTS idx_cxrc_status ON cx_repeat_contacts (status);
CREATE INDEX IF NOT EXISTS idx_cxrc_detection_time ON cx_repeat_contacts (detection_timestamp);

-- 9. Repeat Contact Corrections
CREATE TABLE IF NOT EXISTS cx_repeat_contact_corrections (
    id BIGSERIAL PRIMARY KEY,
    repeat_id VARCHAR(64) NOT NULL REFERENCES cx_repeat_contacts(repeat_id) ON DELETE CASCADE,
    original_status VARCHAR(32) NOT NULL,
    new_status VARCHAR(32) NOT NULL,
    original_confidence VARCHAR(32) NOT NULL,
    new_confidence VARCHAR(32) NOT NULL,
    correction_reason TEXT NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(128) NOT NULL,
    corrected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxrcc_repeat_id ON cx_repeat_contact_corrections (repeat_id);

-- 10. Customer Experience Audit Events
CREATE TABLE IF NOT EXISTS cx_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    actor_id BIGINT,
    actor_name VARCHAR(128),
    actor_role VARCHAR(64),
    details_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_cxae_entity ON cx_audit_events (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_cxae_action ON cx_audit_events (action);
CREATE INDEX IF NOT EXISTS idx_cxae_created_at ON cx_audit_events (created_at);

-- -------------------------------------------------------------------------
-- BASELINE SEED DATA
-- -------------------------------------------------------------------------
INSERT INTO cx_surveys (survey_id, code, name, description, purpose, category_scope, triggering_event, channel, status, current_version, default_csat_scale, default_ces_scale, ces_direction, created_by_id)
VALUES 
    ('CXS-STANDARD-POST-RESOLUTION', 'CXS-POST-RES', 'Standard Customer Resolution & Effort Survey', 'Core post-resolution CSAT (1-5) and Customer Effort Score (1-7) feedback collection rubric.', 'POST_RESOLUTION', 'ALL', 'TICKET_RESOLVED', 'PORTAL', 'PUBLISHED', 1, 'FIVE_POINT', 'SEVEN_POINT', 'HIGHER_IS_EASIER', 1),
    ('CXS-ENTERPRISE-TECH-SUPPORT', 'CXS-TECH-ESC', 'Enterprise Escalation & Technical Resolution Experience', 'Detailed satisfaction survey for critical technical incidents and executive escalations.', 'POST_RESOLUTION', 'TECHNICAL', 'TICKET_CLOSED', 'PORTAL', 'PUBLISHED', 1, 'SEVEN_POINT', 'SEVEN_POINT', 'HIGHER_IS_EASIER', 1)
ON CONFLICT (survey_id) DO NOTHING;

-- Standard Survey Questions
INSERT INTO cx_survey_questions (question_id, survey_id, question_text, question_type, dimension, response_scale, scale_min, scale_max, scale_low_label, scale_high_label, scale_direction, required_flag, display_order)
VALUES 
    ('CXQ-STD-CSAT', 'CXS-STANDARD-POST-RESOLUTION', 'How satisfied are you with the resolution of your support request?', 'CSAT_RATING', 'OVERALL_SATISFACTION', 'FIVE_POINT', 1, 5, 'Very Dissatisfied', 'Very Satisfied', 'HIGHER_IS_EASIER', true, 1),
    ('CXQ-STD-CES', 'CXS-STANDARD-POST-RESOLUTION', 'How easy was it to get the help you needed today?', 'CUSTOMER_EFFORT_RATING', 'EASE_OF_GETTING_HELP', 'SEVEN_POINT', 1, 7, 'Very Difficult', 'Very Easy', 'HIGHER_IS_EASIER', true, 2),
    ('CXQ-STD-COMM', 'CXS-STANDARD-POST-RESOLUTION', 'The support specialist communicated clearly and professionally.', 'SINGLE_CHOICE', 'COMMUNICATION_SATISFACTION', 'FIVE_POINT', 1, 5, 'Strongly Disagree', 'Strongly Agree', 'HIGHER_IS_EASIER', false, 3),
    ('CXQ-STD-CONF', 'CXS-STANDARD-POST-RESOLUTION', 'Do you feel confident that your issue has been completely resolved?', 'YES_NO', 'SOLUTION_CONFIDENCE', 'FIVE_POINT', 0, 1, 'No', 'Yes', 'HIGHER_IS_EASIER', false, 4),
    ('CXQ-STD-TEXT', 'CXS-STANDARD-POST-RESOLUTION', 'What could we have done to make your experience even better?', 'OPTIONAL_TEXT', 'OVERALL_SATISFACTION', 'FIVE_POINT', 0, 0, '', '', 'HIGHER_IS_EASIER', false, 5)
ON CONFLICT (question_id) DO NOTHING;

-- Published Snapshot for Standard Survey v1
INSERT INTO cx_survey_versions (version_id, survey_id, version_number, status, survey_snapshot_json, published_by_id)
VALUES 
    ('CXV-CXS-STANDARD-POST-RESOLUTION-V1', 'CXS-STANDARD-POST-RESOLUTION', 1, 'PUBLISHED', '{"surveyId":"CXS-STANDARD-POST-RESOLUTION","code":"CXS-POST-RES","version":1,"csatScale":"FIVE_POINT","cesScale":"SEVEN_POINT","cesDirection":"HIGHER_IS_EASIER","questionsCount":5}', 1)
ON CONFLICT (version_id) DO NOTHING;

-- Enterprise Technical Questions
INSERT INTO cx_survey_questions (question_id, survey_id, question_text, question_type, dimension, response_scale, scale_min, scale_max, scale_low_label, scale_high_label, scale_direction, required_flag, display_order)
VALUES 
    ('CXQ-TECH-CSAT', 'CXS-ENTERPRISE-TECH-SUPPORT', 'Rate your overall satisfaction with the technical investigation and resolution.', 'CSAT_RATING', 'OVERALL_SATISFACTION', 'SEVEN_POINT', 1, 7, 'Extremely Dissatisfied', 'Extremely Satisfied', 'HIGHER_IS_EASIER', true, 1),
    ('CXQ-TECH-CES', 'CXS-ENTERPRISE-TECH-SUPPORT', 'How easy was it to coordinate diagnostic steps with our technical engineering team?', 'CUSTOMER_EFFORT_RATING', 'EASE_OF_GETTING_HELP', 'SEVEN_POINT', 1, 7, 'Extremely Difficult', 'Extremely Easy', 'HIGHER_IS_EASIER', true, 2),
    ('CXQ-TECH-RES', 'CXS-ENTERPRISE-TECH-SUPPORT', 'Rate the technical competence and diagnostic accuracy demonstrated.', 'SINGLE_CHOICE', 'RESOLUTION_SATISFACTION', 'SEVEN_POINT', 1, 7, 'Poor', 'Outstanding', 'HIGHER_IS_EASIER', true, 3),
    ('CXQ-TECH-TEXT', 'CXS-ENTERPRISE-TECH-SUPPORT', 'Additional engineering or escalation feedback:', 'OPTIONAL_TEXT', 'OVERALL_SATISFACTION', 'SEVEN_POINT', 0, 0, '', '', 'HIGHER_IS_EASIER', false, 4)
ON CONFLICT (question_id) DO NOTHING;

-- Published Snapshot for Tech Survey v1
INSERT INTO cx_survey_versions (version_id, survey_id, version_number, status, survey_snapshot_json, published_by_id)
VALUES 
    ('CXV-CXS-ENTERPRISE-TECH-SUPPORT-V1', 'CXS-ENTERPRISE-TECH-SUPPORT', 1, 'PUBLISHED', '{"surveyId":"CXS-ENTERPRISE-TECH-SUPPORT","code":"CXS-TECH-ESC","version":1,"csatScale":"SEVEN_POINT","cesScale":"SEVEN_POINT","cesDirection":"HIGHER_IS_EASIER","questionsCount":4}', 1)
ON CONFLICT (version_id) DO NOTHING;

