-- =========================================================================================
-- V57_1__recommendation_experiments_and_ab_testing.sql
-- Module 25: Recommendation Experiments, A/B Testing & Ranking Optimization
-- =========================================================================================

-- 1. Master Experiment Table
CREATE TABLE IF NOT EXISTS recommendation_experiments (
    id BIGSERIAL PRIMARY KEY,
    experiment_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    hypothesis TEXT,
    category VARCHAR(50),
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    unit_type VARCHAR(30) NOT NULL DEFAULT 'USER',
    primary_metric VARCHAR(50) NOT NULL DEFAULT 'CLICK_THROUGH_RATE',
    secondary_metrics VARCHAR(255),
    company_id BIGINT,
    target_audience VARCHAR(100) DEFAULT 'ALL',
    min_sample_size INT NOT NULL DEFAULT 100,
    confidence_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.95,
    p95_latency_threshold_ms DOUBLE PRECISION NOT NULL DEFAULT 150.0,
    max_error_rate_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.05,
    max_dismissal_rate_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.20,
    configuration_version INT NOT NULL DEFAULT 1,
    start_date TIMESTAMP,
    end_date TIMESTAMP,
    created_by BIGINT,
    approved_by BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_exp_status_cat ON recommendation_experiments (status, category);
CREATE INDEX IF NOT EXISTS idx_rec_exp_company ON recommendation_experiments (company_id);
CREATE INDEX IF NOT EXISTS idx_rec_exp_created ON recommendation_experiments (created_at);

-- 2. Experiment Variants Table
CREATE TABLE IF NOT EXISTS recommendation_experiment_variants (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    variant_key VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    is_control BOOLEAN NOT NULL DEFAULT FALSE,
    traffic_allocation DOUBLE PRECISION NOT NULL DEFAULT 50.0,
    ranking_strategy VARCHAR(100) DEFAULT 'BALANCED',
    freshness_weight DOUBLE PRECISION,
    preference_weight DOUBLE PRECISION,
    min_score_threshold DOUBLE PRECISION,
    custom_weights_json TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rec_exp_variant UNIQUE (experiment_id, variant_key)
);

CREATE INDEX IF NOT EXISTS idx_rec_var_exp_active ON recommendation_experiment_variants (experiment_id, active);

-- 3. Experiment Assignments (Durable, deterministic allocation table)
CREATE TABLE IF NOT EXISTS recommendation_experiment_assignments (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    unit_type VARCHAR(30) NOT NULL,
    unit_id VARCHAR(100) NOT NULL,
    variant_id BIGINT NOT NULL REFERENCES recommendation_experiment_variants(id) ON DELETE CASCADE,
    variant_key VARCHAR(50) NOT NULL,
    assigned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rec_assignment UNIQUE (experiment_id, unit_id)
);

CREATE INDEX IF NOT EXISTS idx_rec_asgn_exp_var ON recommendation_experiment_assignments (experiment_id, variant_id);
CREATE INDEX IF NOT EXISTS idx_rec_asgn_unit ON recommendation_experiment_assignments (unit_id);

-- 4. Experiment Exposures (Real exposure tracking distinguishing assignment from visibility)
CREATE TABLE IF NOT EXISTS recommendation_experiment_exposures (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES recommendation_experiment_variants(id) ON DELETE CASCADE,
    unit_id VARCHAR(100) NOT NULL,
    tracking_id VARCHAR(100),
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    position INT,
    ranking_version VARCHAR(50),
    exposed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_exp_var ON recommendation_experiment_exposures (experiment_id, variant_id);
CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_unit ON recommendation_experiment_exposures (unit_id);
CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_tracking ON recommendation_experiment_exposures (tracking_id);
CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_created ON recommendation_experiment_exposures (exposed_at);

-- 5. Experiment Audit History
CREATE TABLE IF NOT EXISTS recommendation_experiment_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    performed_by BIGINT,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    reason TEXT,
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_exp_audit_exp ON recommendation_experiment_audit_logs (experiment_id, created_at);
