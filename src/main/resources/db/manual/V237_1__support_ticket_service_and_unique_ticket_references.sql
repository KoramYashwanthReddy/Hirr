-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V237.1
-- DOMAIN: SUPPORT_TICKET_SERVICE_AND_UNIQUE_TICKET_REFERENCES
-- MODULE: 21 - Support Ticket Service & Unique Ticket Reference Management
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TICKETS TABLE
CREATE TABLE IF NOT EXISTS support_tickets (
    id BIGSERIAL PRIMARY KEY,
    public_reference VARCHAR(32) NOT NULL UNIQUE,
    requester_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    requester_email VARCHAR(128) NOT NULL,
    requester_name VARCHAR(128),
    company_id VARCHAR(64),
    subject VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    channel VARCHAR(32) NOT NULL DEFAULT 'WEB_PORTAL',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_st_public_ref ON support_tickets (public_reference);
CREATE INDEX IF NOT EXISTS idx_st_requester ON support_tickets (requester_user_id);
CREATE INDEX IF NOT EXISTS idx_st_company ON support_tickets (company_id);
CREATE INDEX IF NOT EXISTS idx_st_status ON support_tickets (status);
CREATE INDEX IF NOT EXISTS idx_st_created_at ON support_tickets (created_at DESC);

-- 2. SUPPORT TICKET AUDIT LOG TABLE
CREATE TABLE IF NOT EXISTS support_ticket_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT,
    public_reference VARCHAR(32) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    action VARCHAR(32) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    details TEXT,
    client_ip VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sta_audit_id ON support_ticket_audits (audit_id);
CREATE INDEX IF NOT EXISTS idx_sta_ticket_ref ON support_ticket_audits (public_reference);
CREATE INDEX IF NOT EXISTS idx_sta_actor ON support_ticket_audits (actor_user_id);
CREATE INDEX IF NOT EXISTS idx_sta_timestamp ON support_ticket_audits (timestamp DESC);

-- 3. SEED CANONICAL BASELINE SUPPORT TICKETS
INSERT INTO support_tickets (id, public_reference, requester_user_id, requester_email, requester_name, company_id, subject, description, status, priority, channel)
VALUES
    (1, 'HIRR-7K4P9X2M', 4, 'agent.triage@hyrrapp.com', 'Alex Mercer', 'COMP-ACME-CORP', 'Cannot modify company billing signatory', 'Encountering step-up customer verification challenge timeout when attempting to transfer billing ownership.', 'OPEN', 'HIGH', 'WEB_PORTAL'),
    (2, 'HIRR-9B2N5V8K', 3, 'specialist.tech@hyrrapp.com', 'Sarah Connor', 'COMP-ACME-CORP', 'Webhook delivery failure on referral events', 'Inbound webhook endpoint receiving 504 Gateway Timeout during candidate verification sync.', 'OPEN', 'NORMAL', 'WEB_PORTAL'),
    (3, 'HIRR-3M8W1Q7Z', 5, 'recruiter.alpha@partner.com', 'Elena Rostova', 'COMP-BETA-INC', 'Need assistance with GDPR unredacted candidate export', 'Requesting compliance data export authorization for European Union audit team review.', 'OPEN', 'NORMAL', 'WEB_PORTAL'),
    (4, 'HIRR-4D6F8S2A', 4, 'agent.triage@hyrrapp.com', 'Alex Mercer', NULL, 'Personal candidate profile visibility inquiry', 'How can I ensure my personal candidate profile is hidden from current employer recruiters?', 'OPEN', 'NORMAL', 'WEB_PORTAL'),
    (5, 'HIRR-1X9C4V3B', 2, 'lead.support@hyrrapp.com', 'David Miller', 'COMP-ACME-CORP', 'SSO SAML certificate rotation completed', 'Annual SAML signing certificate rotation has been completed successfully and verified in staging.', 'RESOLVED', 'NORMAL', 'WEB_PORTAL')
ON CONFLICT (public_reference) DO NOTHING;

-- 4. SEED CANONICAL BASELINE TICKET AUDIT ENTRIES
INSERT INTO support_ticket_audits (audit_id, ticket_id, public_reference, actor_user_id, actor_email, action, outcome, details, client_ip)
VALUES
    ('AUD-TCK-001', 1, 'HIRR-7K4P9X2M', 4, 'agent.triage@hyrrapp.com', 'TICKET_CREATED', 'SUCCESS', 'Support ticket created with reference HIRR-7K4P9X2M', '192.168.1.15'),
    ('AUD-TCK-002', 2, 'HIRR-9B2N5V8K', 3, 'specialist.tech@hyrrapp.com', 'TICKET_CREATED', 'SUCCESS', 'Support ticket created with reference HIRR-9B2N5V8K', '192.168.1.20'),
    ('AUD-TCK-003', 1, 'HIRR-7K4P9X2M', 2, 'lead.support@hyrrapp.com', 'TICKET_RETRIEVED', 'SUCCESS', 'Authorized support agent inspection', '192.168.1.10')
ON CONFLICT (audit_id) DO NOTHING;

