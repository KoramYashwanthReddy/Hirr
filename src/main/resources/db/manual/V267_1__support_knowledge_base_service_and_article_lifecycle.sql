-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V267.1
-- DOMAIN: SUPPORT_KNOWLEDGE_BASE
-- MODULE: 56 - Knowledge Base Service & Article Lifecycle Management
-- PHASE: 12 - Knowledge Base & Self-Service Services
-- AUTHOR: HirrApp Enterprise Architecture & Support Operations Team
-- ==============================================================================

-- 1. SUPPORT KNOWLEDGE ARTICLES TABLE
CREATE TABLE IF NOT EXISTS support_knowledge_articles (
    id BIGSERIAL PRIMARY KEY,
    article_id VARCHAR(64) NOT NULL UNIQUE,
    slug VARCHAR(192) NOT NULL UNIQUE,
    title VARCHAR(256) NOT NULL,
    summary TEXT NOT NULL,
    content TEXT NOT NULL,
    article_type VARCHAR(64) NOT NULL DEFAULT 'GENERAL_GUIDE',
    lifecycle_state VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    visibility_scope VARCHAR(32) NOT NULL DEFAULT 'INTERNAL_SUPPORT',
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    primary_category VARCHAR(128) NOT NULL DEFAULT 'GENERAL',
    tags_csv VARCHAR(512),
    language_code VARCHAR(16) NOT NULL DEFAULT 'en',
    estimated_read_time_minutes INT NOT NULL DEFAULT 3,
    view_count INT NOT NULL DEFAULT 0,
    author_id VARCHAR(128) NOT NULL,
    author_name VARCHAR(128) NOT NULL,
    last_modified_by VARCHAR(128) NOT NULL,
    published_by VARCHAR(128),
    published_at TIMESTAMP WITHOUT TIME ZONE,
    archived_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_article_lifecycle CHECK (lifecycle_state IN ('DRAFT', 'PUBLISHED', 'UNPUBLISHED', 'ARCHIVED')),
    CONSTRAINT chk_article_visibility CHECK (visibility_scope IN ('PUBLIC', 'AUTHENTICATED_CUSTOMERS', 'INTERNAL_SUPPORT', 'RESTRICTED_SPECIALISTS')),
    CONSTRAINT chk_article_type CHECK (article_type IN ('GENERAL_GUIDE', 'FAQ', 'TROUBLESHOOTING_GUIDE', 'PROCEDURE_HOWTO', 'POLICY_INFORMATION'))
);

CREATE INDEX IF NOT EXISTS idx_ska_article_id ON support_knowledge_articles (article_id);
CREATE INDEX IF NOT EXISTS idx_ska_slug ON support_knowledge_articles (slug);
CREATE INDEX IF NOT EXISTS idx_ska_lifecycle ON support_knowledge_articles (lifecycle_state);
CREATE INDEX IF NOT EXISTS idx_ska_visibility ON support_knowledge_articles (visibility_scope);
CREATE INDEX IF NOT EXISTS idx_ska_type ON support_knowledge_articles (article_type);
CREATE INDEX IF NOT EXISTS idx_ska_scope ON support_knowledge_articles (scope_type, scope_id);
CREATE INDEX IF NOT EXISTS idx_ska_published_at ON support_knowledge_articles (published_at DESC);

-- 2. SEED CANONICAL PRODUCTION KNOWLEDGE ARTICLES
INSERT INTO support_knowledge_articles (
    article_id, slug, title, summary, content, article_type, lifecycle_state,
    visibility_scope, scope_type, scope_id, primary_category, tags_csv, language_code,
    estimated_read_time_minutes, view_count, author_id, author_name, last_modified_by,
    published_by, published_at, created_at, updated_at, version
) VALUES
(
    'ART-AUTH-RESET-01',
    'how-to-reset-your-account-password',
    'How to Reset Your Account Password and Recover Access',
    'Step-by-step self-service guide to securely reset account credentials, verify registered email identity, and recover portal access.',
    '<h2>Account Password Recovery Overview</h2><p>If you cannot access your HirrApp portal account, you can trigger a secure self-service password reset.</p><ol><li>Navigate to the Login page and click <strong>Forgot Password</strong>.</li><li>Enter your verified email address and submit the request.</li><li>Check your inbox for a one-time verification token valid for 15 minutes.</li><li>Set a compliant password (minimum 12 characters, mixed case, numbers, and symbols).</li></ol><p>If you encounter issues or your account is locked due to consecutive failed attempts, contact the enterprise support desk.</p>',
    'PROCEDURE_HOWTO',
    'PUBLISHED',
    'PUBLIC',
    'GLOBAL',
    NULL,
    'AUTHENTICATION',
    'security,password,login,recovery',
    'en',
    2,
    142,
    'SYSTEM_BOOTSTRAP',
    'Support Operations Team',
    'SYSTEM_BOOTSTRAP',
    'admin@hyrrapp.com',
    CURRENT_TIMESTAMP - INTERVAL '14 days',
    CURRENT_TIMESTAMP - INTERVAL '14 days',
    CURRENT_TIMESTAMP - INTERVAL '14 days',
    0
),
(
    'ART-BILL-INVOICE-01',
    'understanding-billing-cycles-and-invoice-disputes',
    'Understanding Enterprise Billing Cycles & Invoicing Disputes',
    'Explains monthly recurring subscriptions, pro-rated seat licensing adjustments, invoice dispute resolution timelines, and payment receipts.',
    '<h2>Enterprise Invoicing & Payment Terms</h2><p>Enterprise subscription charges generate on the 1st day of each billing cycle.</p><h3>Seat Adjustments</h3><p>New candidate and recruiter seats added during an active term are pro-rated to the remaining cycle duration.</p><h3>Dispute Procedures</h3><p>To dispute an erroneous invoice charge:</p><ul><li>Submit an Enterprise Support Ticket within 30 calendar days of invoice date.</li><li>Provide invoice number, transaction reference, and justification.</li><li>Billing specialists will review and respond within the guaranteed 24-hour SLA window.</li></ul>',
    'GENERAL_GUIDE',
    'PUBLISHED',
    'AUTHENTICATED_CUSTOMERS',
    'GLOBAL',
    NULL,
    'BILLING',
    'billing,invoice,subscription,dispute,seats',
    'en',
    4,
    89,
    'SYSTEM_BOOTSTRAP',
    'Billing Operations Team',
    'SYSTEM_BOOTSTRAP',
    'admin@hyrrapp.com',
    CURRENT_TIMESTAMP - INTERVAL '10 days',
    CURRENT_TIMESTAMP - INTERVAL '10 days',
    CURRENT_TIMESTAMP - INTERVAL '10 days',
    0
),
(
    'ART-SOP-ESCALATE-01',
    'standard-operating-procedure-severity-1-incident-escalation',
    'SOP: Severity-1 Support Incident Escalation and Management Notification',
    'Internal support protocol for handling critical outages, service disruptions, multi-tenant degradation, and war room coordination.',
    '<h2>Severity-1 Incident Protocol (Internal Only)</h2><p>Severity-1 represents catastrophic loss of platform functionality affecting multiple enterprise employers or payment gateways.</p><h3>Immediate Actions</h3><ol><li>Verify customer verification status and scope of outage.</li><li>Transition ticket priority to CRITICAL.</li><li>Trigger automated notification to Duty Escalation Manager within 5 minutes.</li><li>Open dedicated incident slack channel #incident-sev1-live.</li><li>Post initial customer status update within 15 minutes of confirmation.</li></ol>',
    'TROUBLESHOOTING_GUIDE',
    'PUBLISHED',
    'INTERNAL_SUPPORT',
    'GLOBAL',
    NULL,
    'SUPPORT_OPERATIONS',
    'sop,escalation,sev1,incident,critical',
    'en',
    5,
    215,
    'SYSTEM_BOOTSTRAP',
    'Technical Support Leads',
    'SYSTEM_BOOTSTRAP',
    'admin@hyrrapp.com',
    CURRENT_TIMESTAMP - INTERVAL '7 days',
    CURRENT_TIMESTAMP - INTERVAL '7 days',
    CURRENT_TIMESTAMP - INTERVAL '7 days',
    0
),
(
    'ART-TNS-FRAUD-01',
    'trust-safety-handling-fraudulent-recruiter-profiles',
    'Trust & Safety: Handling Suspected Fraudulent Company Profiles',
    'Restricted specialist guidance for investigating spoofed employer identities, unverified recruiter domains, and credential harvesting attempts.',
    '<h2>Fraudulent Recruiter Investigation (Restricted Access)</h2><p>This procedure is restricted to Trust and Safety specialists and Super Administrators.</p><h3>Red Flags</h3><ul><li>Free webmail addresses claiming Fortune 500 company ownership without corporate domain verification.</li><li>Sudden bulk job postings with off-platform Telegram/WhatsApp interview instructions.</li><li>Requests for applicant financial details or upfront equipment fee deposits.</li></ul><h3>Mitigation Protocol</h3><p>Place account in IMMEDIATE_REVIEW, freeze active job listings, and submit evidence file to legal compliance.</p>',
    'POLICY_INFORMATION',
    'PUBLISHED',
    'RESTRICTED_SPECIALISTS',
    'GLOBAL',
    NULL,
    'TRUST_AND_SAFETY',
    'fraud,safety,recruiter,compliance,spoofing',
    'en',
    6,
    54,
    'SYSTEM_BOOTSTRAP',
    'Trust & Safety Officers',
    'SYSTEM_BOOTSTRAP',
    'admin@hyrrapp.com',
    CURRENT_TIMESTAMP - INTERVAL '5 days',
    CURRENT_TIMESTAMP - INTERVAL '5 days',
    CURRENT_TIMESTAMP - INTERVAL '5 days',
    0
)
ON CONFLICT (article_id) DO NOTHING;

