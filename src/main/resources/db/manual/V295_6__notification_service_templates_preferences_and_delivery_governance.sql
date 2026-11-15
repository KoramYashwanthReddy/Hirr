-- V295_6: Module 92 - Notification Service, Templates, Preferences & Delivery Governance

CREATE TABLE IF NOT EXISTS support_notification_templates (
    template_id VARCHAR(64) PRIMARY KEY,
    template_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL DEFAULT 'MULTI_CHANNEL',
    subject_template VARCHAR(500) NOT NULL,
    title_template VARCHAR(255) NOT NULL,
    body_template TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    version INT NOT NULL DEFAULT 1,
    variable_schema_json TEXT,
    company_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_snt_category ON support_notification_templates(category);
CREATE INDEX IF NOT EXISTS idx_snt_status ON support_notification_templates(status);
CREATE INDEX IF NOT EXISTS idx_snt_company ON support_notification_templates(company_id);

CREATE TABLE IF NOT EXISTS support_notification_template_versions (
    version_id VARCHAR(64) PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL REFERENCES support_notification_templates(template_id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    subject_template VARCHAR(500) NOT NULL,
    title_template VARCHAR(255) NOT NULL,
    body_template TEXT NOT NULL,
    variable_schema_json TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
    published_by VARCHAR(100),
    published_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sntv_template_version UNIQUE (template_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_sntv_template ON support_notification_template_versions(template_id);

CREATE TABLE IF NOT EXISTS support_notification_preferences (
    preference_id VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT,
    category VARCHAR(64) NOT NULL,
    channel_in_app BOOLEAN NOT NULL DEFAULT TRUE,
    channel_email BOOLEAN NOT NULL DEFAULT TRUE,
    quiet_hours_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    quiet_hours_start TIME,
    quiet_hours_end TIME,
    timezone VARCHAR(64) DEFAULT 'UTC',
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_snp_user_category UNIQUE (user_id, category)
);

CREATE INDEX IF NOT EXISTS idx_snp_user ON support_notification_preferences(user_id);
CREATE INDEX IF NOT EXISTS idx_snp_company ON support_notification_preferences(company_id);

CREATE TABLE IF NOT EXISTS support_notification_policies (
    policy_id VARCHAR(64) PRIMARY KEY,
    category VARCHAR(64) NOT NULL UNIQUE,
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_channels VARCHAR(128) NOT NULL DEFAULT 'IN_APP,EMAIL',
    enforce_delivery BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT,
    updated_by VARCHAR(100),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS support_notification_records (
    record_id VARCHAR(64) PRIMARY KEY,
    recipient_id BIGINT NOT NULL,
    recipient_email VARCHAR(255),
    company_id BIGINT,
    category VARCHAR(64) NOT NULL,
    event_type VARCHAR(64),
    template_id VARCHAR(64),
    template_version INT,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    rendered_subject VARCHAR(500),
    read_at TIMESTAMP WITH TIME ZONE,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'DISPATCHED',
    suppression_reason VARCHAR(255),
    correlation_id VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_snr_recipient ON support_notification_records(recipient_id);
CREATE INDEX IF NOT EXISTS idx_snr_recipient_read ON support_notification_records(recipient_id, is_read);
CREATE INDEX IF NOT EXISTS idx_snr_category ON support_notification_records(category);
CREATE INDEX IF NOT EXISTS idx_snr_correlation ON support_notification_records(correlation_id);

CREATE TABLE IF NOT EXISTS support_notification_deliveries (
    delivery_id VARCHAR(64) PRIMARY KEY,
    notification_record_id VARCHAR(64) NOT NULL REFERENCES support_notification_records(record_id) ON DELETE CASCADE,
    channel VARCHAR(32) NOT NULL,
    destination VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DELIVERED',
    failure_category VARCHAR(64) NOT NULL DEFAULT 'NONE',
    failure_summary VARCHAR(500),
    delivered_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_snd_record ON support_notification_deliveries(notification_record_id);
CREATE INDEX IF NOT EXISTS idx_snd_status ON support_notification_deliveries(status);
CREATE INDEX IF NOT EXISTS idx_snd_channel ON support_notification_deliveries(channel);

CREATE TABLE IF NOT EXISTS support_notification_audit_events (
    audit_id VARCHAR(64) PRIMARY KEY,
    action VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id VARCHAR(64) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    details TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_snae_target ON support_notification_audit_events(target_type, target_id);

-- Seed Baseline Mandatory & System Policies
INSERT INTO support_notification_policies (policy_id, category, is_mandatory, allowed_channels, enforce_delivery, description, updated_by)
VALUES
('SNP-POL-SEC', 'SECURITY_COMPLIANCE', TRUE, 'IN_APP,EMAIL', TRUE, 'Mandatory security and compliance alerts. User suppression prohibited.', 'SYSTEM'),
('SNP-POL-SYS', 'SYSTEM_ALERT', TRUE, 'IN_APP,EMAIL', TRUE, 'Critical system degradation or emergency maintenance notices.', 'SYSTEM'),
('SNP-POL-TKT', 'TICKET_LIFECYCLE', FALSE, 'IN_APP,EMAIL', FALSE, 'Standard ticket updates, status changes, and resolutions.', 'SYSTEM'),
('SNP-POL-AUT', 'AUTOMATION_DISPATCH', FALSE, 'IN_APP,EMAIL', FALSE, 'Workflow automation dispatch notifications.', 'SYSTEM'),
('SNP-POL-SLA', 'SLA_BREACH', FALSE, 'IN_APP,EMAIL', FALSE, 'SLA warning and breach notifications for team members.', 'SYSTEM'),
('SNP-POL-AGN', 'AGENT_ASSIGNMENT', FALSE, 'IN_APP,EMAIL', FALSE, 'Direct agent assignment and queue reassignment alerts.', 'SYSTEM'),
('SNP-POL-INC', 'INCIDENT_UPDATE', FALSE, 'IN_APP,EMAIL', FALSE, 'Major incident updates and communications.', 'SYSTEM')
ON CONFLICT (category) DO NOTHING;

-- Seed Standard Support Notification Templates
INSERT INTO support_notification_templates (
    template_id, template_key, name, category, channel, subject_template, title_template, body_template, status, version, variable_schema_json, created_by
) VALUES
('SNT-001', 'NOTIF-TMPL-TICKET-CREATED', 'Ticket Created Acknowledgement', 'TICKET_LIFECYCLE', 'MULTI_CHANNEL',
 'Your ticket {{ticketReference}} has been received',
 'Ticket {{ticketReference}} Created',
 'Hello {{recipientName}}, your ticket {{ticketReference}} regarding "{{ticketSubject}}" has been registered and assigned to our team.',
 'PUBLISHED', 1, '["ticketReference","recipientName","ticketSubject"]', 'SYSTEM'),
('SNT-002', 'NOTIF-TMPL-TICKET-ASSIGNED', 'Agent Ticket Assignment Notification', 'AGENT_ASSIGNMENT', 'IN_APP',
 'Ticket {{ticketReference}} assigned to you',
 'New Ticket Assignment: {{ticketReference}}',
 'Ticket {{ticketReference}} ({{ticketSubject}}) in queue {{queueName}} has been assigned to you.',
 'PUBLISHED', 1, '["ticketReference","ticketSubject","queueName"]', 'SYSTEM'),
('SNT-003', 'NOTIF-TMPL-TICKET-RESOLVED', 'Ticket Resolved Notice', 'TICKET_LIFECYCLE', 'MULTI_CHANNEL',
 'Ticket {{ticketReference}} has been marked as resolved',
 'Ticket {{ticketReference}} Resolved',
 'Hello {{recipientName}}, ticket {{ticketReference}} has been resolved. If you need further assistance, you can reopen it or respond directly.',
 'PUBLISHED', 1, '["ticketReference","recipientName"]', 'SYSTEM'),
('SNT-004', 'NOTIF-TMPL-SLA-WARNING', 'SLA Approaching Breach Warning', 'SLA_BREACH', 'IN_APP',
 'URGENT: SLA deadline approaching for {{ticketReference}}',
 'SLA Warning: {{ticketReference}}',
 'Ticket {{ticketReference}} is within warning threshold of its SLA resolution target at {{slaBreachTime}}.',
 'PUBLISHED', 1, '["ticketReference","slaBreachTime"]', 'SYSTEM'),
('SNT-005', 'NOTIF-TMPL-SECURITY-ALERT', 'Security Incident Compliance Alert', 'SECURITY_COMPLIANCE', 'MULTI_CHANNEL',
 'SECURITY ALERT: Immediate attention required on {{ticketReference}}',
 'Security Compliance Notification',
 'A critical security action was recorded for {{ticketReference}}. Immediate review required.',
 'PUBLISHED', 1, '["ticketReference"]', 'SYSTEM')
ON CONFLICT (template_key) DO NOTHING;

-- Seed Versions for Initial Templates
INSERT INTO support_notification_template_versions (
    version_id, template_id, version_number, subject_template, title_template, body_template, variable_schema_json, status, published_by
) VALUES
('SNTV-001-V1', 'SNT-001', 1, 'Your ticket {{ticketReference}} has been received', 'Ticket {{ticketReference}} Created', 'Hello {{recipientName}}, your ticket {{ticketReference}} regarding "{{ticketSubject}}" has been registered and assigned to our team.', '["ticketReference","recipientName","ticketSubject"]', 'PUBLISHED', 'SYSTEM'),
('SNTV-002-V1', 'SNT-002', 1, 'Ticket {{ticketReference}} assigned to you', 'New Ticket Assignment: {{ticketReference}}', 'Ticket {{ticketReference}} ({{ticketSubject}}) in queue {{queueName}} has been assigned to you.', '["ticketReference","ticketSubject","queueName"]', 'PUBLISHED', 'SYSTEM'),
('SNTV-003-V1', 'SNT-003', 1, 'Ticket {{ticketReference}} has been marked as resolved', 'Ticket {{ticketReference}} Resolved', 'Hello {{recipientName}}, ticket {{ticketReference}} has been resolved. If you need further assistance, you can reopen it or respond directly.', '["ticketReference","recipientName"]', 'PUBLISHED', 'SYSTEM'),
('SNTV-004-V1', 'SNT-004', 1, 'URGENT: SLA deadline approaching for {{ticketReference}}', 'SLA Warning: {{ticketReference}}', 'Ticket {{ticketReference}} is within warning threshold of its SLA resolution target at {{slaBreachTime}}.', '["ticketReference","slaBreachTime"]', 'PUBLISHED', 'SYSTEM'),
('SNTV-005-V1', 'SNT-005', 1, 'SECURITY ALERT: Immediate attention required on {{ticketReference}}', 'Security Compliance Notification', 'A critical security action was recorded for {{ticketReference}}. Immediate review required.', '["ticketReference"]', 'PUBLISHED', 'SYSTEM')
ON CONFLICT (template_id, version_number) DO NOTHING;

