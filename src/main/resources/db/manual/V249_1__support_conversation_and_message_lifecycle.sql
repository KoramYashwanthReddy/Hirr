-- ============================================================================
-- V249_1: MODULE 36 - SUPPORT CONVERSATION SERVICE & MESSAGE LIFECYCLE MANAGEMENT
-- ============================================================================

CREATE TABLE IF NOT EXISTS support_conversations (
    id BIGSERIAL PRIMARY KEY,
    conversation_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    company_id VARCHAR(64),
    message_count INT NOT NULL DEFAULT 0,
    last_message_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS support_messages (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(64) NOT NULL UNIQUE,
    conversation_id VARCHAR(64) NOT NULL,
    ticket_reference VARCHAR(32) NOT NULL,
    sender_user_id BIGINT NOT NULL,
    sender_email VARCHAR(255) NOT NULL,
    sender_name VARCHAR(150) NOT NULL,
    sender_role VARCHAR(100) NOT NULL,
    sender_type VARCHAR(32) NOT NULL, -- 'CUSTOMER', 'AGENT', 'SYSTEM'
    content TEXT NOT NULL,
    visibility VARCHAR(32) NOT NULL DEFAULT 'PUBLIC',
    company_id VARCHAR(64),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    edited_at TIMESTAMP WITH TIME ZONE,
    client_idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_sm_conversation FOREIGN KEY (conversation_id) REFERENCES support_conversations(conversation_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_sc_ticket_ref ON support_conversations (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sc_company ON support_conversations (company_id);
CREATE INDEX IF NOT EXISTS idx_sm_conversation_ordered ON support_messages (conversation_id, created_at ASC, id ASC);
CREATE INDEX IF NOT EXISTS idx_sm_ticket_ref ON support_messages (ticket_reference, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_sm_sender ON support_messages (sender_user_id);

-- Seed Initial Support Conversations
INSERT INTO support_conversations (conversation_id, ticket_reference, status, company_id, message_count, last_message_at)
VALUES
    ('CONV-HIRR-1X9C4V3B', 'HIRR-1X9C4V3B', 'ACTIVE', 'GLOBAL', 3, CURRENT_TIMESTAMP),
    ('CONV-HIRR-2Y8D5W4C', 'HIRR-2Y8D5W4C', 'ACTIVE', 'COMP-ACME-CORP', 2, CURRENT_TIMESTAMP)
ON CONFLICT (conversation_id) DO NOTHING;

-- Seed Initial Customer-Visible Messages
INSERT INTO support_messages (message_id, conversation_id, ticket_reference, sender_user_id, sender_email, sender_name, sender_role, sender_type, content, visibility, is_edited)
VALUES
    ('MSG-001', 'CONV-HIRR-1X9C4V3B', 'HIRR-1X9C4V3B', 2, 'candidate@hirrapp.com', 'Jane Candidate', 'ROLE_USER', 'CUSTOMER', 'Hello, I am getting an SSO error during Google OAuth login on the mobile portal. Please assist.', 'PUBLIC', false),
    ('MSG-002', 'CONV-HIRR-1X9C4V3B', 'HIRR-1X9C4V3B', 101, 'agent@hyrrapp.com', 'Sarah Agent', 'ROLE_SUPPORT_AGENT', 'AGENT', 'Hi Jane, we have identified the issue. Our identity provider certificates were refreshed. Could you please try again in an incognito window?', 'PUBLIC', false),
    ('MSG-003', 'CONV-HIRR-1X9C4V3B', 'HIRR-1X9C4V3B', 2, 'candidate@hirrapp.com', 'Jane Candidate', 'ROLE_USER', 'CUSTOMER', 'Thank you Sarah! That resolved it. I am able to access my profile now.', 'PUBLIC', false),
    ('MSG-004', 'CONV-HIRR-2Y8D5W4C', 'HIRR-2Y8D5W4C', 3, 'acme.recruiter@acmecorp.com', 'Acme Recruiter', 'ROLE_RECRUITER', 'CUSTOMER', 'Our annual enterprise invoice has an incorrect VAT exemption number. Need this re-issued.', 'PUBLIC', false),
    ('MSG-005', 'CONV-HIRR-2Y8D5W4C', 'HIRR-2Y8D5W4C', 105, 'acme.agent@hyrrapp.com', 'Elena Acme Specialist', 'ROLE_SUPPORT_AGENT', 'AGENT', 'Hello Acme team, our finance department is reviewing the VAT exemption documentation now.', 'PUBLIC', false)
ON CONFLICT (message_id) DO NOTHING;

