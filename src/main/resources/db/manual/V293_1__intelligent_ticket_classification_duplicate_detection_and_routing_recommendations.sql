-- =============================================================================
-- HIRRAPP ENTERPRISE DATABASE MIGRATION
-- Phase 17: AI-Assisted Support Services
-- Module 82: Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations
-- Script: V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql
-- =============================================================================

-- 1. TICKET CLASSIFICATION RECOMMENDATIONS
CREATE TABLE IF NOT EXISTS support_ticket_classifications (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    suggested_category_id BIGINT,
    suggested_category_code VARCHAR(64),
    suggested_category_name VARCHAR(128),
    suggested_subcategory_id BIGINT,
    suggested_subcategory_code VARCHAR(64),
    suggested_subcategory_name VARCHAR(128),
    suggested_priority VARCHAR(32),                -- P1, P2, P3, P4
    suggested_urgency VARCHAR(32),                 -- LOW, MEDIUM, HIGH, CRITICAL
    suggested_impact VARCHAR(32),                  -- LOW, MEDIUM, HIGH, EXTENSIVE
    confidence_score NUMERIC(5, 4),
    classification_method VARCHAR(64) NOT NULL,    -- 'AI_ASSISTED', 'RULE_BASED_FALLBACK'
    rationale TEXT,
    evidence_extracted TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'SUGGESTED', -- 'SUGGESTED', 'ACCEPTED', 'CORRECTED', 'REJECTED'
    reviewed_by_user_id VARCHAR(64),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_stc_ticket_ref ON support_ticket_classifications(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_stc_ticket_id ON support_ticket_classifications(ticket_id);
CREATE INDEX IF NOT EXISTS idx_stc_company_id ON support_ticket_classifications(company_id);
CREATE INDEX IF NOT EXISTS idx_stc_status ON support_ticket_classifications(status);

-- 2. TICKET CLASSIFICATION HISTORY & AUDIT
CREATE TABLE IF NOT EXISTS support_ticket_classification_history (
    id BIGSERIAL PRIMARY KEY,
    classification_id BIGINT NOT NULL REFERENCES support_ticket_classifications(id) ON DELETE CASCADE,
    ticket_reference VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,                   -- 'GENERATED', 'ACCEPTED', 'CORRECTED', 'REJECTED'
    previous_category_name VARCHAR(128),
    new_category_name VARCHAR(128),
    actor_user_id VARCHAR(64) NOT NULL,
    actor_role VARCHAR(64),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_stch_classification_id ON support_ticket_classification_history(classification_id);
CREATE INDEX IF NOT EXISTS idx_stch_ticket_ref ON support_ticket_classification_history(ticket_reference);

-- 3. TICKET DUPLICATE CANDIDATES & MATCHES
CREATE TABLE IF NOT EXISTS support_ticket_duplicate_candidates (
    id BIGSERIAL PRIMARY KEY,
    source_ticket_id BIGINT NOT NULL,
    source_ticket_reference VARCHAR(64) NOT NULL,
    candidate_ticket_id BIGINT NOT NULL,
    candidate_ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    similarity_score NUMERIC(5, 4) NOT NULL,       -- Normalized 0.0000 to 1.0000
    match_type VARCHAR(32) NOT NULL,               -- 'STRONG_DUPLICATE', 'POSSIBLE_RELATED', 'WEAK_MATCH'
    similarity_factors TEXT,                       -- JSON breakdown of subject, body, error codes
    match_rationale TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'DETECTED', -- 'DETECTED', 'CONFIRMED_DUPLICATE', 'NOT_DUPLICATE', 'DISMISSED'
    reviewed_by_user_id VARCHAR(64),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_stdc_source_ref ON support_ticket_duplicate_candidates(source_ticket_reference);
CREATE INDEX IF NOT EXISTS idx_stdc_candidate_ref ON support_ticket_duplicate_candidates(candidate_ticket_reference);
CREATE INDEX IF NOT EXISTS idx_stdc_company_id ON support_ticket_duplicate_candidates(company_id);
CREATE INDEX IF NOT EXISTS idx_stdc_status ON support_ticket_duplicate_candidates(status);

-- 4. TICKET ROUTING RECOMMENDATIONS
CREATE TABLE IF NOT EXISTS support_ticket_routing_recommendations (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    ticket_reference VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    recommended_queue_id VARCHAR(64),
    recommended_queue_name VARCHAR(128),
    recommended_team_id VARCHAR(64),
    recommended_team_name VARCHAR(128),
    recommended_specialist_id VARCHAR(64),
    recommended_specialist_name VARCHAR(255),
    routing_score NUMERIC(5, 4) NOT NULL,
    recommendation_basis VARCHAR(64) NOT NULL,     -- 'CATEGORY_MATCH', 'SKILL_MATCH', 'WORKLOAD_BALANCED'
    rationale TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'GENERATED', -- 'GENERATED', 'ACCEPTED', 'REJECTED', 'SUPERSEDED'
    decision_by_user_id VARCHAR(64),
    decision_at TIMESTAMP WITHOUT TIME ZONE,
    decision_notes TEXT,
    resulting_assignment_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_strr_ticket_ref ON support_ticket_routing_recommendations(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_strr_queue_id ON support_ticket_routing_recommendations(recommended_queue_id);
CREATE INDEX IF NOT EXISTS idx_strr_status ON support_ticket_routing_recommendations(status);

-- 5. TRIAGE OPERATIONAL AUDIT LOGS
CREATE TABLE IF NOT EXISTS support_ticket_triage_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,             -- 'CLASSIFICATION_REQUESTED', 'DUPLICATE_CHECK_RUN', 'ROUTING_ACCEPTED'
    details TEXT,
    actor_user_id VARCHAR(64) NOT NULL,
    actor_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sttal_ticket_ref ON support_ticket_triage_audit_logs(ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sttal_created_at ON support_ticket_triage_audit_logs(created_at DESC);

-- =============================================================================
-- BASELINE SEED RECORDS
-- =============================================================================

INSERT INTO support_ticket_classifications (
    ticket_id, ticket_reference, company_id, suggested_category_code, suggested_category_name,
    suggested_priority, suggested_urgency, suggested_impact, confidence_score,
    classification_method, rationale, status
) VALUES 
(1001, 'HIRR-TK-1001', 'COMP-ENT-001', 'TECHNICAL', 'Technical & Infrastructure Support', 'P2', 'HIGH', 'MEDIUM', 0.9400, 'AI_ASSISTED', 'High latency and TLS handshakes in payment checkout.', 'SUGGESTED')
ON CONFLICT DO NOTHING;

INSERT INTO support_ticket_duplicate_candidates (
    source_ticket_id, source_ticket_reference, candidate_ticket_id, candidate_ticket_reference,
    company_id, similarity_score, match_type, similarity_factors, match_rationale, status
) VALUES 
(1001, 'HIRR-TK-1001', 998, 'HIRR-TK-0998', 'COMP-ENT-001', 0.8800, 'STRONG_DUPLICATE', '{"subjectOverlap":0.90,"sharedErrorCode":"TLS_TIMEOUT"}', 'Both tickets describe checkout connection resets during payment webhook processing.', 'DETECTED')
ON CONFLICT DO NOTHING;

INSERT INTO support_ticket_routing_recommendations (
    ticket_id, ticket_reference, company_id, recommended_queue_id, recommended_queue_name,
    recommended_team_id, recommended_team_name, routing_score, recommendation_basis, rationale, status
) VALUES 
(1001, 'HIRR-TK-1001', 'COMP-ENT-001', 'QUEUE-BILLING-TECH', 'Billing Technical Integrations Queue', 'TEAM-FIN-ENG', 'Financial Engineering Support', 0.9200, 'SKILL_MATCH', 'Specialist queue matches payment gateway and TLS reproduction capabilities.', 'GENERATED')
ON CONFLICT DO NOTHING;

