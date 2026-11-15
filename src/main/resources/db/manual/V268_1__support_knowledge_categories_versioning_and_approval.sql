-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V268.1
-- DOMAIN: SUPPORT_KNOWLEDGE_BASE
-- MODULE: 57 - Knowledge Categories, Article Versioning & Publishing Approval
-- PHASE: 12 - Knowledge Base & Self-Service Services
-- AUTHOR: HirrApp Enterprise Architecture & Support Operations Team
-- ==============================================================================

-- 1. KNOWLEDGE CATEGORIES TABLE
CREATE TABLE IF NOT EXISTS support_knowledge_categories (
    id BIGSERIAL PRIMARY KEY,
    category_id VARCHAR(64) NOT NULL UNIQUE,
    slug VARCHAR(192) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    parent_category_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    display_order INT NOT NULL DEFAULT 0,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_skc_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX IF NOT EXISTS idx_skc_cat_id ON support_knowledge_categories (category_id);
CREATE INDEX IF NOT EXISTS idx_skc_slug ON support_knowledge_categories (slug);
CREATE INDEX IF NOT EXISTS idx_skc_parent ON support_knowledge_categories (parent_category_id);
CREATE INDEX IF NOT EXISTS idx_skc_status ON support_knowledge_categories (status);

-- 2. ARTICLE REVISIONS TABLE (Immutable Historical Snapshots)
CREATE TABLE IF NOT EXISTS support_knowledge_article_revisions (
    id BIGSERIAL PRIMARY KEY,
    revision_id VARCHAR(64) NOT NULL UNIQUE,
    article_id VARCHAR(64) NOT NULL REFERENCES support_knowledge_articles(article_id) ON DELETE CASCADE,
    revision_number INT NOT NULL,
    title VARCHAR(256) NOT NULL,
    summary TEXT NOT NULL,
    content TEXT NOT NULL,
    article_type VARCHAR(64) NOT NULL,
    visibility_scope VARCHAR(32) NOT NULL,
    category_id VARCHAR(64),
    tags_csv VARCHAR(512),
    language_code VARCHAR(16) NOT NULL DEFAULT 'en',
    author_id VARCHAR(128) NOT NULL,
    author_name VARCHAR(128) NOT NULL,
    change_summary TEXT,
    restored_from_revision INT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_skar_article_revision UNIQUE (article_id, revision_number)
);

CREATE INDEX IF NOT EXISTS idx_skar_article_id ON support_knowledge_article_revisions (article_id, revision_number DESC);
CREATE INDEX IF NOT EXISTS idx_skar_revision_id ON support_knowledge_article_revisions (revision_id);

-- 3. ARTICLE PUBLISHING APPROVAL REQUESTS TABLE
CREATE TABLE IF NOT EXISTS support_knowledge_approval_requests (
    id BIGSERIAL PRIMARY KEY,
    request_id VARCHAR(64) NOT NULL UNIQUE,
    article_id VARCHAR(64) NOT NULL REFERENCES support_knowledge_articles(article_id) ON DELETE CASCADE,
    revision_id VARCHAR(64) NOT NULL,
    revision_number INT NOT NULL,
    requesting_user_id VARCHAR(128) NOT NULL,
    requesting_user_name VARCHAR(128) NOT NULL,
    workflow_state VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    assigned_reviewer_id VARCHAR(128),
    assigned_reviewer_name VARCHAR(128),
    decision_timestamp TIMESTAMP WITHOUT TIME ZONE,
    decision_maker_id VARCHAR(128),
    decision_maker_name VARCHAR(128),
    rejection_reason TEXT,
    review_comments TEXT,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_skar_wf_state CHECK (workflow_state IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN'))
);

CREATE INDEX IF NOT EXISTS idx_ska_req_id ON support_knowledge_approval_requests (request_id);
CREATE INDEX IF NOT EXISTS idx_ska_req_article ON support_knowledge_approval_requests (article_id);
CREATE INDEX IF NOT EXISTS idx_ska_req_state ON support_knowledge_approval_requests (workflow_state);

-- 4. SEED INITIAL CANONICAL CATEGORIES
INSERT INTO support_knowledge_categories (
    category_id, slug, name, description, parent_category_id, status, display_order, scope_type
) VALUES
('CAT-AUTH', 'authentication-and-access', 'Authentication & Access', 'Guides for user credentials, MFA, and SSO identity setup', NULL, 'ACTIVE', 1, 'GLOBAL'),
('CAT-BILLING', 'billing-and-subscriptions', 'Billing & Invoicing', 'Enterprise billing cycles, subscription tiers, and disputes', NULL, 'ACTIVE', 2, 'GLOBAL'),
('CAT-SOP', 'support-operations-sop', 'Support Operations SOP', 'Standard operating procedures and severity incident protocols', NULL, 'ACTIVE', 3, 'GLOBAL'),
('CAT-TRUST', 'trust-safety-and-compliance', 'Trust, Safety & Compliance', 'Fraud mitigation, legal compliance, and candidate privacy', NULL, 'ACTIVE', 4, 'GLOBAL')
ON CONFLICT (category_id) DO NOTHING;

-- 5. INITIALIZE REVISION 1 FOR EXISTING CANONICAL ARTICLES
INSERT INTO support_knowledge_article_revisions (
    revision_id, article_id, revision_number, title, summary, content, article_type,
    visibility_scope, category_id, tags_csv, language_code, author_id, author_name,
    change_summary, created_at
)
SELECT
    'REV-' || article_id || '-1',
    article_id,
    1,
    title,
    summary,
    content,
    article_type,
    visibility_scope,
    'CAT-AUTH',
    tags_csv,
    language_code,
    author_id,
    author_name,
    'Baseline revision 1 initialized from published article',
    created_at
FROM support_knowledge_articles
ON CONFLICT (article_id, revision_number) DO NOTHING;
