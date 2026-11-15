-- =============================================================================
-- V270_1: SUPPORT GUIDED TROUBLESHOOTING & SELF-SERVICE RESOLUTION (MODULE 59)
-- =============================================================================

CREATE TABLE IF NOT EXISTS support_troubleshooting_flows (
    id BIGSERIAL PRIMARY KEY,
    flow_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(256) NOT NULL,
    description TEXT,
    issue_type VARCHAR(64) NOT NULL,
    applicable_context VARCHAR(64) NOT NULL,
    target_role VARCHAR(64),
    lifecycle_state VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    entry_node_id VARCHAR(64) NOT NULL,
    nodes_json TEXT NOT NULL,
    flow_version INT NOT NULL DEFAULT 1,
    created_by VARCHAR(128) NOT NULL,
    updated_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    opt_lock_version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_stf_flow_id ON support_troubleshooting_flows(flow_id);
CREATE INDEX IF NOT EXISTS idx_stf_issue_type ON support_troubleshooting_flows(issue_type);
CREATE INDEX IF NOT EXISTS idx_stf_context ON support_troubleshooting_flows(applicable_context);
CREATE INDEX IF NOT EXISTS idx_stf_lifecycle ON support_troubleshooting_flows(lifecycle_state);

CREATE TABLE IF NOT EXISTS support_troubleshooting_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL UNIQUE,
    flow_id VARCHAR(64) NOT NULL,
    flow_version INT NOT NULL DEFAULT 1,
    user_id BIGINT,
    user_email VARCHAR(256),
    company_id VARCHAR(64),
    current_node_id VARCHAR(64) NOT NULL,
    session_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    final_outcome VARCHAR(32),
    steps_completed INT NOT NULL DEFAULT 0,
    history_json TEXT,
    ticket_reference VARCHAR(64),
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_activity_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    opt_lock_version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sts_session_id ON support_troubleshooting_sessions(session_id);
CREATE INDEX IF NOT EXISTS idx_sts_flow_id ON support_troubleshooting_sessions(flow_id);
CREATE INDEX IF NOT EXISTS idx_sts_user_id ON support_troubleshooting_sessions(user_id);
CREATE INDEX IF NOT EXISTS idx_sts_status ON support_troubleshooting_sessions(session_status);
CREATE INDEX IF NOT EXISTS idx_sts_outcome ON support_troubleshooting_sessions(final_outcome);
CREATE INDEX IF NOT EXISTS idx_sts_ticket_ref ON support_troubleshooting_sessions(ticket_reference);

-- Seed Canonical Troubleshooting Flows
INSERT INTO support_troubleshooting_flows (
    flow_id, title, description, issue_type, applicable_context, target_role,
    lifecycle_state, entry_node_id, nodes_json, flow_version, created_by, updated_by
) VALUES
(
    'FLOW-LOGIN-MFA',
    'Login & 2FA Authentication Troubleshooter',
    'Step-by-step diagnostic guide for resolving credential rejections, missing MFA codes, and session authentication locks.',
    'AUTHENTICATION',
    'USER_PROFILE',
    'ALL',
    'PUBLISHED',
    'node-start',
    '[{"nodeId":"node-start","nodeType":"QUESTION","title":"Identify Authentication Obstacle","instructionContent":"Select the primary issue preventing you from signing in to your HirrApp workspace.","diagnosticQuestion":"What obstacle are you encountering?","options":[{"optionKey":"MFA_CODE_MISSING","label":"MFA verification code is not arriving","targetNodeId":"node-mfa-steps"},{"optionKey":"PASSWORD_REJECTED","label":"Password rejected or account temporarily locked","targetNodeId":"node-pwd-article"}],"articleId":null,"isTerminal":false,"terminalOutcome":null},{"nodeId":"node-mfa-steps","nodeType":"ACTION_GUIDANCE","title":"MFA Code Delivery Instructions","instructionContent":"1. Check your spam and junk folders.\n2. Verify that your cellular carrier is not filtering SMS short-codes.\n3. Wait 60 seconds and request a single new code.\n4. Ensure system device time is set to automatic synchronization.","diagnosticQuestion":null,"options":[{"optionKey":"CONT","label":"I have tried these steps","targetNodeId":"node-check-resolved"}],"articleId":null,"isTerminal":false,"terminalOutcome":null},{"nodeId":"node-pwd-article","nodeType":"ARTICLE_REFERENCE","title":"Account Security & Password Protocol","instructionContent":"Please review our official security guidelines and password self-service recovery procedures in article ART-SEC-001.","diagnosticQuestion":null,"options":[{"optionKey":"CONT","label":"I have reviewed the policy","targetNodeId":"node-check-resolved"}],"articleId":"ART-SEC-001","isTerminal":false,"terminalOutcome":null},{"nodeId":"node-check-resolved","nodeType":"RESOLUTION_CHECK","title":"Verify Access Status","instructionContent":"Did the recommended instructions allow you to successfully sign in?","diagnosticQuestion":"Has your issue been resolved?","options":[{"optionKey":"RESOLVED_YES","label":"Yes, I have successfully signed in!","targetNodeId":"node-terminal-resolved"},{"optionKey":"RESOLVED_NO","label":"No, I still cannot access my account","targetNodeId":"node-terminal-escalate"}],"articleId":null,"isTerminal":false,"terminalOutcome":null},{"nodeId":"node-terminal-resolved","nodeType":"RESOLVED","title":"Access Restored","instructionContent":"Great! Your self-service troubleshooting session is now complete.","diagnosticQuestion":null,"options":[],"articleId":null,"isTerminal":true,"terminalOutcome":"RESOLVED"},{"nodeId":"node-terminal-escalate","nodeType":"ESCALATION","title":"Escalate to Support Specialist","instructionContent":"Self-service was unable to restore access. Escalate directly to our Support Security Queue for assisted recovery.","diagnosticQuestion":null,"options":[],"articleId":null,"isTerminal":true,"terminalOutcome":"ESCALATED"}]',
    1,
    'system-seed',
    'system-seed'
),
(
    'FLOW-BILLING-INVOICE',
    'Billing & Invoice Inquiries Troubleshooter',
    'Guided diagnostic journey to resolve unexpected charge queries, payment retries, and invoice receipt generation.',
    'BILLING',
    'BILLING_WORKSPACE',
    'COMPANY_ADMIN',
    'PUBLISHED',
    'node-start',
    '[{"nodeId":"node-start","nodeType":"QUESTION","title":"Select Billing Inquiry","instructionContent":"Identify the billing discrepancy or transaction query requiring assistance.","diagnosticQuestion":"What billing issue needs resolution?","options":[{"optionKey":"INVOICE_DISCREPANCY","label":"Invoice amount differs from expectation","targetNodeId":"node-invoice-article"},{"optionKey":"PAYMENT_FAILED","label":"Payment processing retry failed","targetNodeId":"node-payment-guidance"}],"articleId":null,"isTerminal":false,"terminalOutcome":null},{"nodeId":"node-invoice-article","nodeType":"ARTICLE_REFERENCE","title":"Enterprise Billing Policy Review","instructionContent":"Please consult article ART-BILL-001 for seat licensing and recurring prorations.","diagnosticQuestion":null,"options":[{"optionKey":"CONT","label":"Continue to verification","targetNodeId":"node-check-resolved"}],"articleId":"ART-BILL-001","isTerminal":false,"terminalOutcome":null},{"nodeId":"node-payment-guidance","nodeType":"ACTION_GUIDANCE","title":"Payment Method Update Guidance","instructionContent":"1. Navigate to Billing Settings.\n2. Confirm that 3D-Secure authentication is supported on the card.\n3. Re-save the payment card to trigger a clean authorization test.","diagnosticQuestion":null,"options":[{"optionKey":"CONT","label":"Payment method updated","targetNodeId":"node-check-resolved"}],"articleId":null,"isTerminal":false,"terminalOutcome":null},{"nodeId":"node-check-resolved","nodeType":"RESOLUTION_CHECK","title":"Verify Billing Resolution","instructionContent":"Did the guidance resolve your billing concern?","diagnosticQuestion":"Is your billing question answered?","options":[{"optionKey":"YES","label":"Yes, invoice and payment are verified","targetNodeId":"node-terminal-resolved"},{"optionKey":"NO","label":"No, escalation to Billing Specialist needed","targetNodeId":"node-terminal-escalate"}],"articleId":null,"isTerminal":false,"terminalOutcome":null},{"nodeId":"node-terminal-resolved","nodeType":"RESOLVED","title":"Billing Issue Resolved","instructionContent":"Your self-service session has concluded successfully.","diagnosticQuestion":null,"options":[],"articleId":null,"isTerminal":true,"terminalOutcome":"RESOLVED"},{"nodeId":"node-terminal-escalate","nodeType":"ESCALATION","title":"Escalate to Billing Specialist","instructionContent":"We are ready to connect you with our Billing Support Queue.","diagnosticQuestion":null,"options":[],"articleId":null,"isTerminal":true,"terminalOutcome":"ESCALATED"}]',
    1,
    'system-seed',
    'system-seed'
)
ON CONFLICT (flow_id) DO NOTHING;

