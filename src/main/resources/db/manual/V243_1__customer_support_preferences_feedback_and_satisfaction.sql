-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V243.1
-- DOMAIN: CUSTOMER_SUPPORT_PREFERENCES_FEEDBACK_AND_SATISFACTION
-- MODULE: 30 - Customer Support Preferences, Feedback & Satisfaction Experience
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. CUSTOMER SUPPORT PREFERENCES TABLE
CREATE TABLE IF NOT EXISTS customer_support_preferences (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    feedback_invitations_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    preferred_channel VARCHAR(32) NOT NULL DEFAULT 'IN_APP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_csp_preferred_channel ON customer_support_preferences (preferred_channel);

-- 2. SUPPORT TICKET FEEDBACK TABLE
CREATE TABLE IF NOT EXISTS support_ticket_feedback (
    id BIGSERIAL PRIMARY KEY,
    feedback_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    requester_user_id BIGINT NOT NULL,
    requester_email VARCHAR(128) NOT NULL,
    requester_name VARCHAR(128),
    rating INT NOT NULL CHECK (rating >= 1 AND rating <= 5),
    feedback_category VARCHAR(64),
    comment TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stf_ticket_requester UNIQUE (ticket_id, requester_user_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stf_feedback_id ON support_ticket_feedback (feedback_id);
CREATE INDEX IF NOT EXISTS idx_stf_ticket_id ON support_ticket_feedback (ticket_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_stf_public_ref ON support_ticket_feedback (public_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_stf_requester_user ON support_ticket_feedback (requester_user_id);
CREATE INDEX IF NOT EXISTS idx_stf_rating ON support_ticket_feedback (rating);

