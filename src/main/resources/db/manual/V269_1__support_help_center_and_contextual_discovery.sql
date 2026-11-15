-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V269.1
-- DOMAIN: SUPPORT_KNOWLEDGE_BASE
-- MODULE: 58 - Role-Specific Help Center & Contextual Knowledge Discovery
-- PHASE: 12 - Knowledge Base & Self-Service Services
-- AUTHOR: HirrApp Enterprise Architecture & Support Operations Team
-- ==============================================================================

-- 1. CONTEXTUAL KNOWLEDGE MAPPINGS TABLE
CREATE TABLE IF NOT EXISTS support_knowledge_context_mappings (
    id BIGSERIAL PRIMARY KEY,
    mapping_id VARCHAR(64) NOT NULL UNIQUE,
    context_id VARCHAR(64) NOT NULL,
    article_id VARCHAR(64) NOT NULL REFERENCES support_knowledge_articles(article_id) ON DELETE CASCADE,
    target_role VARCHAR(64),
    priority_weight INT NOT NULL DEFAULT 50,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(256),
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_skcm_priority CHECK (priority_weight >= 1 AND priority_weight <= 100)
);

CREATE INDEX IF NOT EXISTS idx_skcm_mapping_id ON support_knowledge_context_mappings (mapping_id);
CREATE INDEX IF NOT EXISTS idx_skcm_context_id ON support_knowledge_context_mappings (context_id);
CREATE INDEX IF NOT EXISTS idx_skcm_article_id ON support_knowledge_context_mappings (article_id);
CREATE INDEX IF NOT EXISTS idx_skcm_target_role ON support_knowledge_context_mappings (target_role);
CREATE INDEX IF NOT EXISTS idx_skcm_active ON support_knowledge_context_mappings (is_active);

-- Seed Canonical Contextual Discovery Mappings
INSERT INTO support_knowledge_context_mappings (mapping_id, context_id, article_id, target_role, priority_weight, is_active, description, created_by, updated_by)
VALUES
('MAP-CTX-AUTH-01', 'USER_PROFILE', 'ART-AUTH-RESET-01', NULL, 90, TRUE, 'Candidate/User password reset and account credentials', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'),
('MAP-CTX-BILL-01', 'BILLING_WORKSPACE', 'ART-BILL-INVOICE-01', NULL, 95, TRUE, 'Subscription billing, invoices, and payment failure resolution', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'),
('MAP-CTX-SOP-01', 'SUPPORT_TICKET', 'ART-SOP-ESCALATE-01', 'SUPPORT_AGENT', 90, TRUE, 'Standard operating procedure for ticket severity escalation', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'),
('MAP-CTX-TNS-01', 'CANDIDATE_REVIEW', 'ART-TNS-FRAUD-01', 'RECRUITER', 85, TRUE, 'Candidate identity verification and fraud prevention protocols', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'),
('MAP-CTX-KNOW-01', 'KNOWLEDGE_MANAGEMENT', 'ART-SOP-ESCALATE-01', 'SUPPORT_ADMIN', 80, TRUE, 'Knowledge base operational governance and escalation', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP')
ON CONFLICT (mapping_id) DO NOTHING;

