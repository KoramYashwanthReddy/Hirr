-- =============================================================================
-- HIRRAPP ENTERPRISE DATABASE MIGRATION
-- Phase 16: Major Incidents & Enterprise Escalations
-- Module 79: Incident Communications, Service Status & Recovery Updates
-- Script: V290_1__incident_communications_service_status_and_recovery_updates.sql
-- =============================================================================

-- 1. INCIDENT COMMUNICATIONS TABLE
CREATE TABLE IF NOT EXISTS incident_communications (
    id BIGSERIAL PRIMARY KEY,
    communication_reference VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT REFERENCES major_incidents(id) ON DELETE CASCADE,
    incident_reference VARCHAR(64) NOT NULL,
    communication_type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message_body TEXT NOT NULL,
    intended_audience VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_STAFF',
    visibility VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_ONLY',
    lifecycle_status VARCHAR(64) NOT NULL DEFAULT 'DRAFT',
    current_version INT NOT NULL DEFAULT 1,
    author_user_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    author_email VARCHAR(255),
    author_role VARCHAR(64),
    approver_user_id VARCHAR(64),
    approver_name VARCHAR(255),
    approver_email VARCHAR(255),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    approval_notes TEXT,
    rejection_reason TEXT,
    publisher_user_id VARCHAR(64),
    publisher_name VARCHAR(255),
    published_at TIMESTAMP WITHOUT TIME ZONE,
    scheduled_publish_at TIMESTAMP WITHOUT TIME ZONE,
    withdrawn_at TIMESTAMP WITHOUT TIME ZONE,
    withdrawn_by_user_id VARCHAR(64),
    withdrawn_by_name VARCHAR(255),
    withdrawal_reason TEXT,
    is_corrected BOOLEAN NOT NULL DEFAULT false,
    corrected_by_communication_id BIGINT,
    corrected_communication_reference VARCHAR(64),
    correction_summary TEXT,
    estimated_next_update_at TIMESTAMP WITHOUT TIME ZONE,
    service_status_impact VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_icomm_ref ON incident_communications (communication_reference);
CREATE INDEX IF NOT EXISTS idx_icomm_incident_id ON incident_communications (incident_id);
CREATE INDEX IF NOT EXISTS idx_icomm_type ON incident_communications (communication_type);
CREATE INDEX IF NOT EXISTS idx_icomm_status ON incident_communications (lifecycle_status);
CREATE INDEX IF NOT EXISTS idx_icomm_visibility ON incident_communications (visibility);
CREATE INDEX IF NOT EXISTS idx_icomm_audience ON incident_communications (intended_audience);
CREATE INDEX IF NOT EXISTS idx_icomm_author ON incident_communications (author_user_id);
CREATE INDEX IF NOT EXISTS idx_icomm_published_at ON incident_communications (published_at DESC);
CREATE INDEX IF NOT EXISTS idx_icomm_created_at ON incident_communications (created_at DESC);

-- 2. INCIDENT COMMUNICATION VERSIONS TABLE
CREATE TABLE IF NOT EXISTS incident_communication_versions (
    id BIGSERIAL PRIMARY KEY,
    communication_id BIGINT NOT NULL REFERENCES incident_communications(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    message_body TEXT NOT NULL,
    visibility VARCHAR(64) NOT NULL,
    intended_audience VARCHAR(64) NOT NULL,
    change_summary TEXT,
    author_user_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_icv_comm_id ON incident_communication_versions (communication_id);
CREATE INDEX IF NOT EXISTS idx_icv_version ON incident_communication_versions (communication_id, version_number);

-- 3. INCIDENT COMMUNICATION APPROVALS TABLE
CREATE TABLE IF NOT EXISTS incident_communication_approvals (
    id BIGSERIAL PRIMARY KEY,
    communication_id BIGINT NOT NULL REFERENCES incident_communications(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    decision VARCHAR(32) NOT NULL,
    reviewer_user_id VARCHAR(64) NOT NULL,
    reviewer_name VARCHAR(255) NOT NULL,
    reviewer_role VARCHAR(64),
    decision_notes TEXT,
    decided_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ica_comm_id ON incident_communication_approvals (communication_id);
CREATE INDEX IF NOT EXISTS idx_ica_reviewer ON incident_communication_approvals (reviewer_user_id);
CREATE INDEX IF NOT EXISTS idx_ica_decided_at ON incident_communication_approvals (decided_at DESC);

-- 4. INCIDENT SERVICE STATUSES TABLE
CREATE TABLE IF NOT EXISTS incident_service_statuses (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT REFERENCES major_incidents(id) ON DELETE SET NULL,
    incident_reference VARCHAR(64),
    service_name VARCHAR(64) NOT NULL,
    service_display_name VARCHAR(255) NOT NULL,
    current_status VARCHAR(64) NOT NULL DEFAULT 'OPERATIONAL',
    status_summary TEXT,
    visibility VARCHAR(64) NOT NULL DEFAULT 'PUBLIC_STATUS',
    last_reported_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reported_by_user_id VARCHAR(64),
    reported_by_name VARCHAR(255),
    communication_id BIGINT REFERENCES incident_communications(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iss_service_name ON incident_service_statuses (service_name);
CREATE INDEX IF NOT EXISTS idx_iss_status ON incident_service_statuses (current_status);
CREATE INDEX IF NOT EXISTS idx_iss_incident_id ON incident_service_statuses (incident_id);
CREATE INDEX IF NOT EXISTS idx_iss_visibility ON incident_service_statuses (visibility);

-- 5. INCIDENT RECOVERY UPDATES TABLE
CREATE TABLE IF NOT EXISTS incident_recovery_updates (
    id BIGSERIAL PRIMARY KEY,
    recovery_update_reference VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL REFERENCES major_incidents(id) ON DELETE CASCADE,
    incident_reference VARCHAR(64) NOT NULL,
    recovery_stage VARCHAR(64) NOT NULL DEFAULT 'INVESTIGATION',
    summary TEXT NOT NULL,
    mitigations_confirmed TEXT,
    remaining_known_issues TEXT,
    verification_status VARCHAR(64) NOT NULL DEFAULT 'NOT_STARTED',
    verification_details TEXT,
    estimated_resolution_time TIMESTAMP WITHOUT TIME ZONE,
    is_estimate_explicitly_unknown BOOLEAN NOT NULL DEFAULT true,
    uncertainty_notes TEXT,
    visibility VARCHAR(64) NOT NULL DEFAULT 'INTERNAL_ONLY',
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT',
    author_user_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    published_by_user_id VARCHAR(64),
    published_by_name VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_iru_ref ON incident_recovery_updates (recovery_update_reference);
CREATE INDEX IF NOT EXISTS idx_iru_incident_id ON incident_recovery_updates (incident_id);
CREATE INDEX IF NOT EXISTS idx_iru_stage ON incident_recovery_updates (recovery_stage);
CREATE INDEX IF NOT EXISTS idx_iru_status ON incident_recovery_updates (status);
CREATE INDEX IF NOT EXISTS idx_iru_visibility ON incident_recovery_updates (visibility);

-- 6. INCIDENT COMMUNICATION DELIVERY RECORDS TABLE
CREATE TABLE IF NOT EXISTS incident_communication_delivery_records (
    id BIGSERIAL PRIMARY KEY,
    communication_id BIGINT NOT NULL REFERENCES incident_communications(id) ON DELETE CASCADE,
    communication_reference VARCHAR(64) NOT NULL,
    delivery_channel VARCHAR(64) NOT NULL,
    recipient_type VARCHAR(64) NOT NULL,
    recipient_target VARCHAR(255) NOT NULL,
    delivery_status VARCHAR(64) NOT NULL DEFAULT 'QUEUED',
    attempt_count INT NOT NULL DEFAULT 1,
    provider_message_id VARCHAR(128),
    provider_response_code VARCHAR(64),
    error_message TEXT,
    delivered_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_icdr_comm_id ON incident_communication_delivery_records (communication_id);
CREATE INDEX IF NOT EXISTS idx_icdr_status ON incident_communication_delivery_records (delivery_status);
CREATE INDEX IF NOT EXISTS idx_icdr_channel ON incident_communication_delivery_records (delivery_channel);

-- 7. INCIDENT PUBLICATION AUDIT RECORDS TABLE
CREATE TABLE IF NOT EXISTS incident_publication_audit_records (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT REFERENCES major_incidents(id) ON DELETE SET NULL,
    communication_id BIGINT REFERENCES incident_communications(id) ON DELETE SET NULL,
    recovery_update_id BIGINT REFERENCES incident_recovery_updates(id) ON DELETE SET NULL,
    action_type VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor_user_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    ip_address VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ipar_incident_id ON incident_publication_audit_records (incident_id);
CREATE INDEX IF NOT EXISTS idx_ipar_comm_id ON incident_publication_audit_records (communication_id);
CREATE INDEX IF NOT EXISTS idx_ipar_action ON incident_publication_audit_records (action_type);
CREATE INDEX IF NOT EXISTS idx_ipar_created_at ON incident_publication_audit_records (created_at DESC);

-- =============================================================================
-- BASELINE SEED DATA
-- Baseline initial seed records for INC-2026-0001
-- =============================================================================

INSERT INTO incident_communications (
    id, communication_reference, incident_id, incident_reference, communication_type,
    title, message_body, intended_audience, visibility, lifecycle_status,
    current_version, author_user_id, author_name, author_email, author_role,
    approver_user_id, approver_name, approver_email, approved_at, approval_notes,
    publisher_user_id, publisher_name, published_at, service_status_impact,
    is_corrected, version, created_at, updated_at
) VALUES (
    1, 'COMM-2026-0001', 1, 'INC-2026-0001', 'INITIAL_ACKNOWLEDGEMENT',
    'Investigating Payment Gateway Timeouts and Webhook Latency',
    'We are currently investigating elevated latency and intermittent timeouts affecting payment webhook callbacks. Engineering teams have been mobilized and are actively investigating.',
    'PUBLIC', 'PUBLIC_STATUS', 'PUBLISHED',
    1, '1', 'Incident Commander', 'commander@hyrrapp.com', 'INCIDENT_COMMANDER',
    '1', 'Incident Commander', 'commander@hyrrapp.com', CURRENT_TIMESTAMP - INTERVAL '3 hours', 'Approved for public advisory publication.',
    '1', 'Incident Commander', CURRENT_TIMESTAMP - INTERVAL '3 hours', 'DEGRADED_PERFORMANCE',
    false, 0, CURRENT_TIMESTAMP - INTERVAL '3 hours', CURRENT_TIMESTAMP - INTERVAL '3 hours'
) ON CONFLICT (communication_reference) DO NOTHING;

INSERT INTO incident_communication_versions (
    id, communication_id, version_number, title, message_body, visibility,
    intended_audience, change_summary, author_user_id, author_name, created_at
) VALUES (
    1, 1, 1,
    'Investigating Payment Gateway Timeouts and Webhook Latency',
    'We are currently investigating elevated latency and intermittent timeouts affecting payment webhook callbacks. Engineering teams have been mobilized and are actively investigating.',
    'PUBLIC_STATUS', 'PUBLIC', 'Initial approved publication draft',
    '1', 'Incident Commander', CURRENT_TIMESTAMP - INTERVAL '3 hours'
) ON CONFLICT DO NOTHING;

INSERT INTO incident_communication_approvals (
    id, communication_id, version_number, decision, reviewer_user_id,
    reviewer_name, reviewer_role, decision_notes, decided_at
) VALUES (
    1, 1, 1, 'APPROVED', '1',
    'Incident Commander', 'INCIDENT_COMMANDER',
    'Approved for public advisory broadcast on status page.', CURRENT_TIMESTAMP - INTERVAL '3 hours'
) ON CONFLICT DO NOTHING;

INSERT INTO incident_service_statuses (
    id, incident_id, incident_reference, service_name, service_display_name,
    current_status, status_summary, visibility, last_reported_at, reported_by_user_id, reported_by_name
) VALUES
    (1, 1, 'INC-2026-0001', 'PAYMENT_GATEWAY', 'Payment Processing & Subscriptions', 'DEGRADED_PERFORMANCE', 'Intermittent timeout errors on card processing callback rails.', 'PUBLIC_STATUS', CURRENT_TIMESTAMP - INTERVAL '1 hour', '1', 'Incident Commander'),
    (2, NULL, NULL, 'JOB_SEARCH', 'Job Search & Indexing', 'OPERATIONAL', 'All search cluster nodes operational.', 'PUBLIC_STATUS', CURRENT_TIMESTAMP - INTERVAL '1 hour', '1', 'System Monitor'),
    (3, NULL, NULL, 'APPLICATIONS', 'Candidate Applications Pipeline', 'OPERATIONAL', 'Application submission queues operating within SLA.', 'PUBLIC_STATUS', CURRENT_TIMESTAMP - INTERVAL '1 hour', '1', 'System Monitor'),
    (4, NULL, NULL, 'AUTH_SERVICE', 'Authentication & SSO', 'OPERATIONAL', 'Auth tokens and session validation operating normally.', 'PUBLIC_STATUS', CURRENT_TIMESTAMP - INTERVAL '1 hour', '1', 'System Monitor')
ON CONFLICT DO NOTHING;

INSERT INTO incident_recovery_updates (
    id, recovery_update_reference, incident_id, incident_reference, recovery_stage,
    summary, mitigations_confirmed, remaining_known_issues, verification_status,
    verification_details, is_estimate_explicitly_unknown, uncertainty_notes,
    visibility, status, author_user_id, author_name, published_at, published_by_user_id, published_by_name, version
) VALUES (
    1, 'REC-2026-0001', 1, 'INC-2026-0001', 'MITIGATION_APPLIED',
    'Secondary payment rail rerouted successfully. Traffic stabilizing across regions.',
    'Switched 80% of European gateway traffic to backup payment rail.',
    'Residual retry backlog queued for reconciliation.',
    'IN_PROGRESS', 'Monitoring Redis callback latency drop from 1800ms to 95ms.',
    true, 'Exact timeline to full drain depends on partner queue clearing rate.',
    'PUBLIC_STATUS', 'PUBLISHED', '1', 'Incident Commander', CURRENT_TIMESTAMP - INTERVAL '1 hour', '1', 'Incident Commander', 0
) ON CONFLICT (recovery_update_reference) DO NOTHING;

INSERT INTO incident_communication_delivery_records (
    id, communication_id, communication_reference, delivery_channel, recipient_type,
    recipient_target, delivery_status, attempt_count, provider_message_id, provider_response_code
) VALUES (
    1, 1, 'COMM-2026-0001', 'IN_APP_BANNER', 'BROADCAST',
    'broadcast:public_status_page', 'DELIVERED', 1, 'BANNER-MSG-001', '200_OK'
) ON CONFLICT DO NOTHING;

INSERT INTO incident_publication_audit_records (
    id, incident_id, communication_id, recovery_update_id, action_type,
    description, previous_state, new_state, actor_user_id, actor_name, actor_role
) VALUES (
    1, 1, 1, NULL, 'COMMUNICATION_PUBLISHED',
    'Initial public acknowledgement published to status page for INC-2026-0001',
    'APPROVED', 'PUBLISHED', '1', 'Incident Commander', 'INCIDENT_COMMANDER'
) ON CONFLICT DO NOTHING;

-- Reset sequences
SELECT setval(pg_get_serial_sequence('incident_communications', 'id'), COALESCE(MAX(id), 1)) FROM incident_communications;
SELECT setval(pg_get_serial_sequence('incident_communication_versions', 'id'), COALESCE(MAX(id), 1)) FROM incident_communication_versions;
SELECT setval(pg_get_serial_sequence('incident_communication_approvals', 'id'), COALESCE(MAX(id), 1)) FROM incident_communication_approvals;
SELECT setval(pg_get_serial_sequence('incident_service_statuses', 'id'), COALESCE(MAX(id), 1)) FROM incident_service_statuses;
SELECT setval(pg_get_serial_sequence('incident_recovery_updates', 'id'), COALESCE(MAX(id), 1)) FROM incident_recovery_updates;
SELECT setval(pg_get_serial_sequence('incident_communication_delivery_records', 'id'), COALESCE(MAX(id), 1)) FROM incident_communication_delivery_records;
SELECT setval(pg_get_serial_sequence('incident_publication_audit_records', 'id'), COALESCE(MAX(id), 1)) FROM incident_publication_audit_records;

