-- ============================================================================
-- V293_2__natural_language_knowledge_search_and_context_aware_help_recommendations.sql
-- HirrApp — Module 83: Natural-Language Knowledge Search & Context-Aware Help Recommendations
-- Phase 17: AI-Assisted Support Services
-- ============================================================================

-- 1. Search Query Events Table (Privacy-Preserved & Anonymized)
CREATE TABLE IF NOT EXISTS support_knowledge_search_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    user_id VARCHAR(64),
    user_role VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    anonymized_query_hash VARCHAR(128) NOT NULL,
    sanitized_query_preview VARCHAR(128),
    extracted_intent VARCHAR(64),
    context_type VARCHAR(64) NOT NULL DEFAULT 'HELP_CENTER_SEARCH',
    result_count INTEGER NOT NULL DEFAULT 0,
    top_article_id VARCHAR(64),
    ai_assisted BOOLEAN NOT NULL DEFAULT FALSE,
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_skse_event_id ON support_knowledge_search_events (event_id);
CREATE INDEX IF NOT EXISTS idx_skse_company_id ON support_knowledge_search_events (company_id);
CREATE INDEX IF NOT EXISTS idx_skse_context_type ON support_knowledge_search_events (context_type);
CREATE INDEX IF NOT EXISTS idx_skse_created_at ON support_knowledge_search_events (created_at DESC);

-- 2. Context-Aware Recommendation Feedback Table
CREATE TABLE IF NOT EXISTS support_knowledge_recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    feedback_id VARCHAR(64) NOT NULL UNIQUE,
    article_id VARCHAR(64) NOT NULL,
    article_title VARCHAR(256),
    context_type VARCHAR(64) NOT NULL,
    feedback_type VARCHAR(32) NOT NULL, -- HELPFUL, NOT_HELPFUL, IRRELEVANT, DEFLECTED_TICKET
    rating INTEGER,
    feedback_notes VARCHAR(500),
    actor_user_id VARCHAR(64),
    actor_role VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_skrf_article_id ON support_knowledge_recommendation_feedback (article_id);
CREATE INDEX IF NOT EXISTS idx_skrf_feedback_type ON support_knowledge_recommendation_feedback (feedback_type);
CREATE INDEX IF NOT EXISTS idx_skrf_context_type ON support_knowledge_recommendation_feedback (context_type);
CREATE INDEX IF NOT EXISTS idx_skrf_created_at ON support_knowledge_recommendation_feedback (created_at DESC);

-- Baseline Seed Record for Search Events & Feedback Verification
INSERT INTO support_knowledge_search_events (
    event_id, user_id, user_role, company_id, anonymized_query_hash,
    sanitized_query_preview, extracted_intent, context_type,
    result_count, top_article_id, ai_assisted, execution_time_ms, created_at
) VALUES (
    'SE-INIT-83001', 'SYSTEM', 'ROLE_SUPPORT_AGENT', 'GLOBAL', 'hash_verification_sample',
    'company verification help', 'ACCOUNT_VERIFICATION', 'HELP_CENTER_SEARCH',
    3, 'ART-VERIF-101', TRUE, 42, NOW()
) ON CONFLICT (event_id) DO NOTHING;

