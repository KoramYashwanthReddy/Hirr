-- ============================================================================
-- V248_1: MODULE 35 - SUPPORT AGENT WORKLOAD, AVAILABILITY, SKILLS & PRODUCTIVITY
-- ============================================================================

CREATE TABLE IF NOT EXISTS support_agent_availability (
    agent_user_id BIGINT PRIMARY KEY,
    status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    status_reason VARCHAR(255),
    max_capacity INT NOT NULL DEFAULT 5,
    company_id VARCHAR(64),
    last_updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS support_skills (
    id BIGSERIAL PRIMARY KEY,
    skill_code VARCHAR(64) NOT NULL UNIQUE,
    skill_name VARCHAR(150) NOT NULL,
    description TEXT,
    company_scope VARCHAR(64) DEFAULT 'GLOBAL',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS support_agent_skills (
    id BIGSERIAL PRIMARY KEY,
    agent_user_id BIGINT NOT NULL,
    skill_code VARCHAR(64) NOT NULL,
    proficiency_level VARCHAR(32) NOT NULL DEFAULT 'INTERMEDIATE',
    verification_status VARCHAR(32) NOT NULL DEFAULT 'PROPOSED',
    verified_by_user_id BIGINT,
    verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT uk_sas_agent_skill UNIQUE (agent_user_id, skill_code)
);

CREATE TABLE IF NOT EXISTS support_availability_history (
    id BIGSERIAL PRIMARY KEY,
    agent_user_id BIGINT NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    reason VARCHAR(255),
    actor_user_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_saa_status ON support_agent_availability (status);
CREATE INDEX IF NOT EXISTS idx_saa_company ON support_agent_availability (company_id);
CREATE INDEX IF NOT EXISTS idx_sas_agent ON support_agent_skills (agent_user_id);
CREATE INDEX IF NOT EXISTS idx_sas_skill ON support_agent_skills (skill_code);
CREATE INDEX IF NOT EXISTS idx_sah_agent ON support_availability_history (agent_user_id, created_at DESC);

-- Seed Standard Skills
INSERT INTO support_skills (skill_code, skill_name, description, company_scope, active)
VALUES
    ('SKILL-BILLING-PAYMENTS', 'Billing, Invoicing, Tax & Payment Processing', 'Stripe webhooks, subscription lifecycle, invoice reconciliation, and tax disputes.', 'GLOBAL', true),
    ('SKILL-AUTH-SECURITY', 'SAML/SSO, 2FA, OAuth2 & Identity Verification', 'Identity provider troubleshooting, Okta/Azure AD SAML assertions, and multi-factor auth challenges.', 'GLOBAL', true),
    ('SKILL-API-INTEGRATIONS', 'REST APIs, Webhooks & Enterprise Integration', 'Partner integrations, webhook payload debugging, rate limiting, and SDK troubleshooting.', 'GLOBAL', true),
    ('SKILL-DATABASE-PERF', 'Database Replication, Latency & Query Optimization', 'PostgreSQL replication lag, connection pooling, indexing anomalies, and latency remediation.', 'GLOBAL', true),
    ('SKILL-VIP-ENTERPRISE', 'VIP SLA Handling & Dedicated Enterprise Management', 'High-touch customer handling, rapid escalation triage, and SLA incident response.', 'GLOBAL', true),
    ('SKILL-GENERAL-TRIAGE', 'General Customer Intake & First-Contact Resolution', 'Initial ticket categorization, priority assessment, customer follow-up, and self-service deflection.', 'GLOBAL', true)
ON CONFLICT (skill_code) DO NOTHING;

-- Seed Default Agent Availability for Standard Support Staff
INSERT INTO support_agent_availability (agent_user_id, status, status_reason, max_capacity, company_id)
VALUES
    (101, 'AVAILABLE', 'On Shift - Primary Queue', 6, 'GLOBAL'),
    (102, 'AVAILABLE', 'On Shift - Enterprise Tech Lead', 8, 'GLOBAL'),
    (103, 'BUSY', 'Investigating Tier-3 Database Incidents', 5, 'GLOBAL'),
    (104, 'AVAILABLE', 'On Shift - General Support Specialist', 7, 'GLOBAL'),
    (105, 'AWAY', 'Scheduled Lunch Break', 6, 'GLOBAL')
ON CONFLICT (agent_user_id) DO NOTHING;

-- Seed Verified Agent Skills
INSERT INTO support_agent_skills (agent_user_id, skill_code, proficiency_level, verification_status, verified_by_user_id, verified_at)
VALUES
    (101, 'SKILL-BILLING-PAYMENTS', 'EXPERT', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (101, 'SKILL-GENERAL-TRIAGE', 'INTERMEDIATE', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (102, 'SKILL-AUTH-SECURITY', 'EXPERT', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (102, 'SKILL-API-INTEGRATIONS', 'EXPERT', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (102, 'SKILL-VIP-ENTERPRISE', 'EXPERT', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (103, 'SKILL-DATABASE-PERF', 'EXPERT', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (103, 'SKILL-API-INTEGRATIONS', 'INTERMEDIATE', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (104, 'SKILL-GENERAL-TRIAGE', 'EXPERT', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (104, 'SKILL-BILLING-PAYMENTS', 'INTERMEDIATE', 'VERIFIED', 102, CURRENT_TIMESTAMP),
    (105, 'SKILL-GENERAL-TRIAGE', 'INTERMEDIATE', 'VERIFIED', 102, CURRENT_TIMESTAMP)
ON CONFLICT (agent_user_id, skill_code) DO NOTHING;

