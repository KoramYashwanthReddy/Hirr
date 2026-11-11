-- =============================================================================
-- Migration: V185_1__coordinated_fraud_ring_detection_and_referral_abuse_analysis.sql
-- Module 25: Coordinated Fraud Ring Detection & Referral Abuse Analysis
-- Phase 3 — Referral Intelligence & Fraud Prevention
-- =============================================================================

-- 1. CREATE FRAUD RING ANALYSIS RUNS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_ring_analysis_runs (
    id BIGSERIAL PRIMARY KEY,
    run_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    trigger_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    status VARCHAR(32) NOT NULL DEFAULT 'STARTED',
    nodes_evaluated INTEGER NOT NULL DEFAULT 0,
    edges_evaluated INTEGER NOT NULL DEFAULT 0,
    clusters_found INTEGER NOT NULL DEFAULT 0,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    error_message TEXT,
    triggered_by_user_id BIGINT,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,

    CONSTRAINT chk_analysis_trigger_type CHECK (trigger_type IN ('MANUAL', 'SCHEDULED', 'EVENT_TRIGGERED')),
    CONSTRAINT chk_analysis_run_status CHECK (status IN ('STARTED', 'COMPLETED', 'FAILED', 'TIMED_OUT'))
);

CREATE INDEX IF NOT EXISTS idx_fr_runs_company ON fraud_ring_analysis_runs(company_id);
CREATE INDEX IF NOT EXISTS idx_fr_runs_status ON fraud_ring_analysis_runs(status);
CREATE INDEX IF NOT EXISTS idx_fr_runs_started ON fraud_ring_analysis_runs(started_at DESC);

-- 2. CREATE FRAUD RING CLUSTERS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_ring_clusters (
    id BIGSERIAL PRIMARY KEY,
    cluster_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    analysis_run_id BIGINT REFERENCES fraud_ring_analysis_runs(id) ON DELETE SET NULL,
    cluster_name VARCHAR(255) NOT NULL,
    primary_pattern VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    risk_score INTEGER NOT NULL DEFAULT 50,
    confidence_score DOUBLE PRECISION NOT NULL DEFAULT 0.50,
    status VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    member_count INTEGER NOT NULL DEFAULT 0,
    evidence_count INTEGER NOT NULL DEFAULT 0,
    detection_reasons_json TEXT,
    supporting_signals_json TEXT,
    suggested_action VARCHAR(255),
    cluster_version INTEGER NOT NULL DEFAULT 1,
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fr_cluster_severity CHECK (severity IN ('INFORMATIONAL', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_fr_cluster_score CHECK (risk_score >= 0 AND risk_score <= 100),
    CONSTRAINT chk_fr_cluster_confidence CHECK (confidence_score >= 0.0 AND confidence_score <= 1.0),
    CONSTRAINT chk_fr_cluster_status CHECK (status IN ('DETECTED', 'UNDER_INVESTIGATION', 'DISMISSED', 'CONFIRMED_VIOLATION'))
);

CREATE INDEX IF NOT EXISTS idx_fr_clusters_company ON fraud_ring_clusters(company_id);
CREATE INDEX IF NOT EXISTS idx_fr_clusters_severity ON fraud_ring_clusters(severity);
CREATE INDEX IF NOT EXISTS idx_fr_clusters_status ON fraud_ring_clusters(status);
CREATE INDEX IF NOT EXISTS idx_fr_clusters_pattern ON fraud_ring_clusters(primary_pattern);
CREATE INDEX IF NOT EXISTS idx_fr_clusters_detected ON fraud_ring_clusters(detected_at DESC);

-- 3. CREATE FRAUD RING CLUSTER MEMBERS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_ring_cluster_members (
    id BIGSERIAL PRIMARY KEY,
    cluster_id BIGINT NOT NULL REFERENCES fraud_ring_clusters(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    entity_type VARCHAR(32) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    display_label VARCHAR(255),
    role_in_cluster VARCHAR(64) NOT NULL DEFAULT 'ASSOCIATE',
    metadata_json TEXT,
    added_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fr_member_entity_type CHECK (entity_type IN ('ACCOUNT', 'CANDIDATE', 'REFERRAL', 'APPLICATION', 'CAMPAIGN', 'REWARD_CLAIM')),
    CONSTRAINT chk_fr_member_role CHECK (role_in_cluster IN ('RING_LEADER', 'SYNTHETIC_REFERRER', 'COLLUDING_CANDIDATE', 'ASSOCIATE', 'HUB_ACCOUNT'))
);

CREATE INDEX IF NOT EXISTS idx_fr_members_cluster ON fraud_ring_cluster_members(cluster_id);
CREATE INDEX IF NOT EXISTS idx_fr_members_entity ON fraud_ring_cluster_members(entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_fr_members_company ON fraud_ring_cluster_members(company_id);

-- 4. CREATE FRAUD RING RELATIONSHIP EVIDENCE TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_ring_relationship_evidence (
    id BIGSERIAL PRIMARY KEY,
    cluster_id BIGINT NOT NULL REFERENCES fraud_ring_clusters(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    source_entity_id VARCHAR(100) NOT NULL,
    target_entity_id VARCHAR(100) NOT NULL,
    relationship_type VARCHAR(64) NOT NULL,
    evidence_strength DOUBLE PRECISION NOT NULL DEFAULT 0.50,
    provenance_type VARCHAR(64),
    provenance_reference VARCHAR(128),
    evidence_metadata_json TEXT,
    observed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fr_evidence_strength CHECK (evidence_strength >= 0.0 AND evidence_strength <= 1.0)
);

CREATE INDEX IF NOT EXISTS idx_fr_evidence_cluster ON fraud_ring_relationship_evidence(cluster_id);
CREATE INDEX IF NOT EXISTS idx_fr_evidence_entities ON fraud_ring_relationship_evidence(source_entity_id, target_entity_id);
CREATE INDEX IF NOT EXISTS idx_fr_evidence_company ON fraud_ring_relationship_evidence(company_id);

-- 5. CREATE FRAUD RING DETECTION RULES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_ring_detection_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(100) NOT NULL UNIQUE,
    rule_name VARCHAR(255) NOT NULL,
    description TEXT,
    pattern_category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    min_cluster_size INTEGER NOT NULL DEFAULT 3,
    threshold_value DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    weight INTEGER NOT NULL DEFAULT 20,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    rule_version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fr_rule_severity CHECK (severity IN ('INFORMATIONAL', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_fr_rule_min_size CHECK (min_cluster_size >= 2),
    CONSTRAINT chk_fr_rule_threshold CHECK (threshold_value >= 0.0),
    CONSTRAINT chk_fr_rule_weight CHECK (weight >= 0 AND weight <= 100)
);

CREATE INDEX IF NOT EXISTS idx_fr_rules_code ON fraud_ring_detection_rules(rule_code);
CREATE INDEX IF NOT EXISTS idx_fr_rules_category ON fraud_ring_detection_rules(pattern_category);
CREATE INDEX IF NOT EXISTS idx_fr_rules_enabled ON fraud_ring_detection_rules(enabled);

-- 6. SEED CANONICAL DETECTION RULES
-- =============================================================================
INSERT INTO fraud_ring_detection_rules (
    rule_code, rule_name, description, pattern_category, severity, min_cluster_size, threshold_value, weight, enabled, rule_version
) VALUES
    ('RING_RECIPROCAL_LOOPS', 'Reciprocal & Circular Referral Loops', 'Identifies cyclic referral dependencies where participants cross-refer each other in closed loops.', 'RECIPROCAL_REFERRAL_LOOPS', 'HIGH', 2, 1.0, 30, TRUE, 1),
    ('RING_DENSE_CLIQUE', 'Dense Interconnected Referral Clique', 'Detects abnormally dense subgraphs where participants share an unusually high ratio of referral edges.', 'DENSE_REFERRAL_CLUSTERS', 'MEDIUM', 3, 0.65, 25, TRUE, 1),
    ('RING_REPEATED_DUPLICATES', 'Colluding Duplicate Candidate Network', 'Identifies clusters associated with shared duplicate candidate profiles and resume content collisions.', 'REPEATED_CANDIDATE_ASSOCIATIONS', 'HIGH', 2, 2.0, 35, TRUE, 1),
    ('RING_COORDINATED_REWARDS', 'Synchronized Reward-Seeking Manipulation', 'Detects coordinated multi-account progression through bounty milestones without authentic hiring validation.', 'COORDINATED_REWARD_SEEKING', 'CRITICAL', 3, 3.0, 40, TRUE, 1),
    ('RING_CROSS_CAMPAIGN_COLLUSION', 'Cross-Campaign Multi-Account Collusion', 'Flags closed groups of referrers and candidates repeatedly collaborating across multiple campaigns.', 'CROSS_CAMPAIGN_ABUSE', 'MEDIUM', 3, 2.0, 20, TRUE, 1),
    ('RING_SHARED_TECHNICAL_CONTEXT', 'Shared Device and Subnet Cluster', 'Correlates distinct referral accounts originating from identical device HMACs or coarse network subnets.', 'SHARED_TECHNICAL_INDICATORS', 'MEDIUM', 3, 3.0, 25, TRUE, 1),
    ('RING_TEMPORAL_BURST', 'Synchronized Temporal Referral Burst', 'Identifies rapid-fire referral link generation and claiming occurring within tight synchronized time windows.', 'TEMPORAL_COORDINATION', 'MEDIUM', 3, 300.0, 20, TRUE, 1),
    ('RING_CHAIN_MANIPULATION', 'Synthetic Referral Chain Routing', 'Detects artificial multi-hop routing designed to obscure original referrer attribution.', 'REFERRAL_CHAIN_MANIPULATION', 'HIGH', 3, 2.0, 30, TRUE, 1),
    ('RING_ABNORMAL_CONCENTRATION', 'Disproportionate Group Concentration', 'Flags high-volume campaign concentration where a single insular cluster drives over 60% of referrals.', 'ABNORMAL_GROUP_CONCENTRATION', 'LOW', 4, 0.60, 15, TRUE, 1),
    ('RING_COMPOUND_COLLUSION', 'Multi-Signal Coordinated Collusion', 'Combines independent behavioral, technical, and duplicate signals into an elevated cluster priority.', 'COMBINED_EVIDENCE_PATTERNS', 'CRITICAL', 3, 2.0, 50, TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- 7. SEED MODULE 25 RISK RULES INTO REFERRAL RISK RULES
-- =============================================================================
INSERT INTO referral_risk_rules (
    rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
) VALUES
    ('FRAUD_RING_SUSPICION', 'Suspected Coordinated Fraud Ring Member', 'Participant account belongs to an active, high-severity coordinated fraud ring cluster.', 'IDENTITY_BASELINE', 35, 'HIGH', 'FRAUD_RING_CLUSTER', TRUE, 1),
    ('COORDINATED_CLUSTER_DETECTED', 'Referral Connects Suspicious Cluster Accounts', 'Referral transaction bridges distinct participants belonging to a flagged suspicious cluster.', 'ACTIVITY_PATTERN', 25, 'MEDIUM', 'FRAUD_RING_CLUSTER', TRUE, 1),
    ('RECIPROCAL_REFERRAL_LOOP', 'Reciprocal Referral Loop Cycle Detected', 'Referral transaction forms or participates in a circular reciprocal referral relationship.', 'ATTRIBUTION_INTEGRITY', 30, 'HIGH', 'FRAUD_RING_CLUSTER', TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- 8. REGISTER MIGRATION IN LEDGER (Rank 22)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    22,
    'V185_1__coordinated_fraud_ring_detection_and_referral_abuse_analysis.sql',
    25,
    'Coordinated Fraud Ring Detection & Referral Abuse Analysis',
    'b2c3d4e5f60718293a4b5c6d7e8f90a1',
    'SYSTEM_BOOTSTRAP',
    85,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

