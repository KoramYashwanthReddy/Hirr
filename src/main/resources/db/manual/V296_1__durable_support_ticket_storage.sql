-- Durable ticket and audit storage. Keep this definition in sync with db/schema.sql.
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
    category_id BIGINT,
    category_code VARCHAR(64),
    category_name VARCHAR(128),
    subcategory_id BIGINT,
    subcategory_code VARCHAR(64),
    subcategory_name VARCHAR(128),
    tags_json TEXT,
    custom_fields_json TEXT,
    severity VARCHAR(32) NOT NULL DEFAULT 'SEV_3',
    urgency VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    customer_impact VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL_USER',
    customer_reported_urgency VARCHAR(32),
    customer_reported_impact VARCHAR(32),
    recommended_priority VARCHAR(32),
    priority_override_reason TEXT,
    resolution_summary TEXT,
    waiting_reason TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    assigned_queue_id VARCHAR(64),
    assigned_queue_name VARCHAR(128),
    assigned_team_id VARCHAR(64),
    assigned_team_name VARCHAR(128),
    assigned_agent_id BIGINT,
    assigned_agent_name VARCHAR(128),
    assigned_agent_email VARCHAR(128),
    assigned_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_code VARCHAR(64);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_code VARCHAR(64);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_id BIGINT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_name VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_id BIGINT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_name VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS tags_json TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS custom_fields_json TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS severity VARCHAR(32) NOT NULL DEFAULT 'SEV_3';
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS urgency VARCHAR(32) NOT NULL DEFAULT 'MEDIUM';
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_impact VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL_USER';
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_reported_urgency VARCHAR(32);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_reported_impact VARCHAR(32);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS recommended_priority VARCHAR(32);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS priority_override_reason TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS resolution_summary TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS waiting_reason TEXT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_queue_id VARCHAR(64);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_queue_name VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_team_id VARCHAR(64);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_team_name VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_agent_id BIGINT;
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_agent_name VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_agent_email VARCHAR(128);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_st_public_ref ON support_tickets(public_reference);
CREATE INDEX IF NOT EXISTS idx_st_requester_created ON support_tickets(requester_user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_st_company_status_created ON support_tickets(company_id, status, created_at DESC);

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

CREATE INDEX IF NOT EXISTS idx_sta_ticket_ref_time ON support_ticket_audits(public_reference, timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_sta_actor_time ON support_ticket_audits(actor_user_id, timestamp DESC);

CREATE TABLE IF NOT EXISTS support_ticket_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    activity_type VARCHAR(64) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    description TEXT,
    actor_user_id BIGINT,
    actor_email VARCHAR(128),
    actor_display_name VARCHAR(128),
    actor_type VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER',
    previous_value TEXT,
    new_value TEXT,
    field_name VARCHAR(64),
    reason TEXT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER_VISIBLE',
    metadata_json TEXT,
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE support_ticket_history ALTER COLUMN actor_user_id DROP NOT NULL;
ALTER TABLE support_ticket_history ALTER COLUMN actor_email DROP NOT NULL;
CREATE INDEX IF NOT EXISTS idx_sth_ticket_time ON support_ticket_history(ticket_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sth_ref_time ON support_ticket_history(public_reference, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_sth_visibility ON support_ticket_history(visibility);

CREATE TABLE IF NOT EXISTS support_ticket_resolutions (
    id BIGSERIAL PRIMARY KEY,
    resolution_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    resolution_summary TEXT NOT NULL,
    resolution_category VARCHAR(64) NOT NULL DEFAULT 'WORKAROUND_PROVIDED',
    resolution_method VARCHAR(64) NOT NULL DEFAULT 'IN_APP_CONFIGURATION',
    resolved_by_user_id BIGINT NOT NULL,
    resolved_by_email VARCHAR(128) NOT NULL,
    resolved_by_name VARCHAR(128),
    supporting_evidence_url VARCHAR(255),
    resolution_version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_str_ticket_id ON support_ticket_resolutions(ticket_id);
CREATE INDEX IF NOT EXISTS idx_str_public_ref ON support_ticket_resolutions(public_reference);


