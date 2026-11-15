-- =============================================================================
-- Migration V252_1: Support Saved Replies, Response Templates & Contextual Communication
-- Module 39 of 120 (Phase 8: Conversation & Attachment Services)
-- =============================================================================

CREATE TABLE IF NOT EXISTS support_saved_replies (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(255),
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    body TEXT NOT NULL,
    communication_context VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER_REPLY', -- 'CUSTOMER_REPLY', 'INTERNAL_NOTE', 'BOTH'
    visibility_scope VARCHAR(32) NOT NULL DEFAULT 'COMPANY', -- 'PERSONAL', 'TEAM', 'COMPANY', 'GLOBAL'
    company_id VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    team_id VARCHAR(64),
    creator_user_id BIGINT NOT NULL,
    creator_name VARCHAR(150) NOT NULL,
    creator_email VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- 'ACTIVE', 'ARCHIVED'
    usage_count INT NOT NULL DEFAULT 0,
    tags VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS support_saved_reply_favorites (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_saved_reply_fav UNIQUE (template_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_ssr_template_id ON support_saved_replies(template_id);
CREATE INDEX IF NOT EXISTS idx_ssr_visibility_scope ON support_saved_replies(visibility_scope, company_id);
CREATE INDEX IF NOT EXISTS idx_ssr_creator_status ON support_saved_replies(creator_user_id, status);
CREATE INDEX IF NOT EXISTS idx_ssr_category_status ON support_saved_replies(category, status);
CREATE INDEX IF NOT EXISTS idx_ssr_fav_user ON support_saved_reply_favorites(user_id);

-- Seed Initial System Templates
INSERT INTO support_saved_replies (
    template_id, name, description, category, body,
    communication_context, visibility_scope, company_id,
    creator_user_id, creator_name, creator_email, status, usage_count, tags, version
) VALUES
(
    'TPL-HIRR-001',
    'Initial Case Acknowledgment',
    'Standard greeting and case intake confirmation for new customer inquiries',
    'GENERAL',
    'Hello {{requester.name}},

Thank you for contacting HirrApp Support regarding ticket {{ticket.reference}} ("{{ticket.subject}}").

We have received your request and our team is currently investigating the issue. Your case priority has been set to {{ticket.priority}}. We will follow up with further updates as soon as possible.

Best regards,
{{agent.name}}
HirrApp Customer Support',
    'CUSTOMER_REPLY',
    'GLOBAL',
    'GLOBAL',
    1,
    'System Admin',
    'system@hirrapp.com',
    'ACTIVE',
    12,
    'greeting,intake,acknowledgment',
    1
),
(
    'TPL-HIRR-002',
    'Request for Diagnostic Information',
    'Prompts customer to provide screenshots, reproduction steps, and browser info',
    'TECHNICAL',
    'Hi {{requester.name}},

To help us diagnose and resolve ticket {{ticket.reference}} quickly, could you please provide a few additional details:

1. The exact steps to reproduce the behavior.
2. Relevant screenshots or screen recordings showing the error.
3. Your current browser and operating system version.

Once we receive this information, we will proceed immediately with our investigation.

Thank you for your cooperation!
{{agent.name}}',
    'CUSTOMER_REPLY',
    'GLOBAL',
    'GLOBAL',
    1,
    'System Admin',
    'system@hirrapp.com',
    'ACTIVE',
    8,
    'diagnostics,troubleshooting,info-request',
    1
),
(
    'TPL-HIRR-003',
    'Issue Resolution & Confirmation Request',
    'Notifies customer of applied fix and requests confirmation before closure',
    'CLOSING',
    'Hi {{requester.name}},

We believe the issue described in ticket {{ticket.reference}} ("{{ticket.subject}}") has now been resolved.

Could you please verify that everything is working as expected on your end? If you still experience any issues, simply reply to this thread and we will continue assisting you.

Thank you for choosing HirrApp!
{{agent.name}}',
    'CUSTOMER_REPLY',
    'GLOBAL',
    'GLOBAL',
    1,
    'System Admin',
    'system@hirrapp.com',
    'ACTIVE',
    15,
    'resolution,confirmation,closing',
    1
),
(
    'TPL-HIRR-004',
    'Engineering Escalation Handoff',
    'Internal note template for escalating technical defects to engineering teams',
    'ESCALATION',
    '[ENGINEERING ESCALATION HANDOFF]
Ticket Reference: {{ticket.reference}}
Requester: {{requester.name}} ({{requester.email}})
Current Status: {{ticket.status}} | Priority: {{ticket.priority}}
Assigned Queue: {{ticket.queue}}

Summary of Issue:
- Root cause investigation required.
- Repro steps verified by {{agent.name}}.
- Relevant attachments uploaded to case evidence.

Escalated by: {{agent.name}}',
    'INTERNAL_NOTE',
    'GLOBAL',
    'GLOBAL',
    1,
    'System Admin',
    'system@hirrapp.com',
    'ACTIVE',
    5,
    'internal,escalation,engineering',
    1
),
(
    'TPL-HIRR-005',
    'Billing Verification Record',
    'Internal note summarizing transaction ID, invoice details, and refund status',
    'BILLING',
    '[INTERNAL BILLING RECORD]
Ticket: {{ticket.reference}}
Account Holder: {{requester.name}}
Company: {{company.name}}

Action Performed:
- Verified subscription status and invoice history.
- Escalated to finance/accounts receivable for review.
Notes logged by: {{agent.name}}',
    'INTERNAL_NOTE',
    'GLOBAL',
    'GLOBAL',
    1,
    'System Admin',
    'system@hirrapp.com',
    'ACTIVE',
    3,
    'internal,billing,finance',
    1
)
ON CONFLICT (template_id) DO NOTHING;

